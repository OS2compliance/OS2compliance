package dk.digitalidentity.service;

import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.view.ResponsibleUserView;
import dk.digitalidentity.service.AssetFieldOwnershipService.Client;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Moves the responsibility for resources from one user to another. Used by both the user interface and the API,
 * so the two cannot drift apart.
 */
@Service
@RequiredArgsConstructor
public class ResponsibilityTransferService {
	// The responsibility for the other kinds is derived from these, so there is nothing to transfer
	private static final Set<RelationType> TRANSFERABLE = EnumSet.of(
			RelationType.ASSET, RelationType.DOCUMENT, RelationType.REGISTER, RelationType.STANDARD_SECTION,
			RelationType.SUPPLIER, RelationType.TASK, RelationType.THREAT_ASSESSMENT);

	public enum Role {
		RESPONSIBLE, OVERSIGHT_RESPONSIBLE
	}

	/** maintainedBy: the API key that maintains the system owners of the asset, if that is why it was skipped. */
	public record Skipped(Long id, Role role, String reason, String maintainedBy) {
	}

	public record TransferResult(List<Relatable> transferred, List<Asset> oversightTransferred, List<Skipped> skipped) {
	}

	private final ResponsibleUserViewService responsibleUserViewService;
	private final RelatableService relatableService;
	private final AssetService assetService;
	private final AssetFieldOwnershipService assetFieldOwnershipService;
	private final DocumentService documentService;
	private final RegisterService registerService;
	private final StandardSectionService standardSectionService;
	private final SupplierService supplierService;
	private final TaskService taskService;
	private final ThreatAssessmentService threatAssessmentService;

	/**
	 * What the user is responsible for, of the kinds that can be transferred, ordered by kind and name.
	 * Oversight responsibility is listed separately, see {@link #findOversightTransferable(String)}.
	 */
	public List<Relatable> findTransferable(final String uuid) {
		return relatableService.findAllById(new ArrayList<>(findResponsibleIds(uuid))).stream()
				.filter(relatable -> !relatable.isDeleted() && TRANSFERABLE.contains(relatable.getRelationType()))
				.filter(relatable -> !(relatable instanceof Asset asset) || hasUser(asset.getResponsibleUsers(), uuid))
				.sorted(Comparator.comparing((Relatable relatable) -> relatable.getRelationType().name())
						.thenComparing(Relatable::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList();
	}

	/**
	 * The assets where the user is the oversight responsible, ordered by name.
	 */
	public List<Asset> findOversightTransferable(final String uuid) {
		return relatableService.findAllById(new ArrayList<>(findResponsibleIds(uuid))).stream()
				.filter(relatable -> !relatable.isDeleted() && relatable instanceof Asset)
				.map(Asset.class::cast)
				.filter(asset -> isOversightResponsible(asset, uuid))
				.sorted(Comparator.comparing(Asset::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList();
	}


	/**
	 * Transfers the chosen resources the user is responsible for, and the oversight responsibility on the chosen assets.
	 * Resources the user is not responsible for, that are deleted, or of a kind that cannot be transferred are skipped,
	 * and the reason is part of the result.
	 */
	@Transactional
	public TransferResult transfer(final String fromUuid, final User target, final Collection<Long> relatableIds, final Collection<Long> oversightAssetIds) {
		final Set<Long> owned = findResponsibleIds(fromUuid);
		final List<Relatable> transferred = new ArrayList<>();
		final List<Asset> oversightTransferred = new ArrayList<>();
		final List<Skipped> skipped = new ArrayList<>();
		final Map<Long, Client> maintainers = apiClientsMaintainingSystemOwners(relatableService.findAllById(new ArrayList<>(relatableIds)));
		for (final Long id : relatableIds) {
			final Relatable relatable = owned.contains(id)
					? relatableService.findById(id).filter(found -> !found.isDeleted()).orElse(null)
					: null;
			if (relatable == null) {
				skipped.add(new Skipped(id, Role.RESPONSIBLE, "The user is not responsible for it, or it does not exist", null));
			} else if (!TRANSFERABLE.contains(relatable.getRelationType())) {
				skipped.add(new Skipped(id, Role.RESPONSIBLE, "The responsibility for this kind of resource cannot be transferred", null));
			} else if (relatable instanceof Asset asset && !hasUser(asset.getResponsibleUsers(), fromUuid)) {
				// Without this, replaceResponsible would add the target without removing anyone
				skipped.add(new Skipped(id, Role.RESPONSIBLE, "The user is only the oversight responsible of this asset, which is transferred separately", null));
			} else if (maintainers.get(id) instanceof Client client) {
				skipped.add(new Skipped(id, Role.RESPONSIBLE, "The system owners of this asset are maintained by " + client.name(), client.name()));
			} else {
				transferResponsibility(relatable, fromUuid, target);
				transferred.add(relatable);
			}
		}

		for (final Long id : oversightAssetIds) {
			final Asset asset = assetService.findById(id).filter(found -> !found.isDeleted()).orElse(null);
			if (asset == null || !isOversightResponsible(asset, fromUuid)) {
				skipped.add(new Skipped(id, Role.OVERSIGHT_RESPONSIBLE, "The user is not the oversight responsible of it, or it does not exist", null));
			} else {
				asset.setOversightResponsibleUser(target);
				assetService.save(asset);
				oversightTransferred.add(asset);
			}
		}
		return new TransferResult(transferred, oversightTransferred, skipped);
	}

	/** By asset id. The API key maintaining the system owners blocks the transfer; OS2kitos does not, as an unlinked asset could not be changed otherwise. */
	public Map<Long, Client> apiClientsMaintainingSystemOwners(final Collection<? extends Relatable> relatables) {
		final List<Asset> assets = relatables.stream().filter(Asset.class::isInstance).map(Asset.class::cast).toList();
		final Map<Long, Client> maintainers = new HashMap<>();
		assetFieldOwnershipService.lockedForCurrentUser(assets).forEach((assetId, locked) -> {
			if (locked.get(OwnableAssetField.RESPONSIBLE_USERS) instanceof Client client) {
				maintainers.put(assetId, client);
			}
		});
		return maintainers;
	}

	private static boolean hasUser(final Collection<User> users, final String uuid) {
		return users.stream().anyMatch(user -> user.getUuid().equals(uuid));
	}

	private static boolean isOversightResponsible(final Asset asset, final String uuid) {
		return asset.getOversightResponsibleUser() != null && asset.getOversightResponsibleUser().getUuid().equals(uuid);
	}

	private Set<Long> findResponsibleIds(final String uuid) {
		final ResponsibleUserView view = responsibleUserViewService.findByUserUuid(uuid);
		if (view == null || view.getResponsibleRelatableIds() == null) {
			return Set.of();
		}
		return view.getResponsibleRelatableIds().stream().map(Long::parseLong).collect(Collectors.toSet());
	}

	private void transferResponsibility(final Relatable relatable, final String fromUuid, final User target) {
		switch (relatable.getRelationType()) {
			case ASSET -> {
				final Asset asset = (Asset) relatable;
				replaceResponsible(asset.getResponsibleUsers(), fromUuid, target);
				assetService.save(asset);
			}
			case DOCUMENT -> {
				final Document document = (Document) relatable;
				// A document with a control keeps the control in the year wheel the way it was
				final boolean inYearWheel = documentService.isInYearWheel(document);
				document.setResponsibleUser(target);
				documentService.update(document, inYearWheel);
			}
			case REGISTER -> {
				final Register register = (Register) relatable;
				replaceResponsible(register.getResponsibleUsers(), fromUuid, target);
				registerService.save(register);
			}
			case STANDARD_SECTION -> {
				final StandardSection section = (StandardSection) relatable;
				section.setResponsibleUser(target);
				standardSectionService.save(section);
			}
			case SUPPLIER -> {
				final Supplier supplier = (Supplier) relatable;
				supplier.setResponsibleUser(target);
				supplierService.save(supplier);
			}
			case TASK -> {
				final Task task = (Task) relatable;
				replaceResponsible(task.getResponsibleUsers(), fromUuid, target);
				taskService.saveTask(task);
			}
			case THREAT_ASSESSMENT -> {
				final ThreatAssessment assessment = (ThreatAssessment) relatable;
				assessment.setResponsibleUser(target);
				threatAssessmentService.save(assessment);
			}
			default -> throw new IllegalStateException("Responsibility for " + relatable.getRelationType() + " cannot be transferred");
		}
	}

	// The user who gives up the responsibility is replaced, the other responsible users stay, and nobody gets it twice
	private static void replaceResponsible(final Collection<User> responsibleUsers, final String fromUuid, final User target) {
		responsibleUsers.removeIf(user -> user.getUuid().equals(fromUuid));
		if (responsibleUsers.stream().noneMatch(user -> user.getUuid().equals(target.getUuid()))) {
			responsibleUsers.add(target);
		}
	}
}
