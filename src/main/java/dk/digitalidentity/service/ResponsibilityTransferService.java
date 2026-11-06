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
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.view.ResponsibleUserView;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.ASSOCIATED_DOCUMENT_PROPERTY;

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

	public record Skipped(Long id, String reason) {
	}

	public record TransferResult(List<Relatable> transferred, List<Skipped> skipped) {
	}

	private final ResponsibleUserViewService responsibleUserViewService;
	private final RelatableService relatableService;
	private final RelationService relationService;
	private final AssetService assetService;
	private final DocumentService documentService;
	private final RegisterService registerService;
	private final StandardSectionService standardSectionService;
	private final SupplierService supplierService;
	private final TaskService taskService;
	private final ThreatAssessmentService threatAssessmentService;

	/**
	 * What the user is responsible for, of the kinds that can be transferred, ordered by kind and name.
	 */
	public List<Relatable> findTransferable(final String uuid) {
		return relatableService.findAllById(new ArrayList<>(findResponsibleIds(uuid))).stream()
				.filter(relatable -> !relatable.isDeleted() && TRANSFERABLE.contains(relatable.getRelationType()))
				.sorted(Comparator.comparing((Relatable relatable) -> relatable.getRelationType().name())
						.thenComparing(Relatable::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList();
	}

	/**
	 * Transfers the chosen resources the user is responsible for. Resources the user is not responsible for, that are
	 * deleted, or of a kind that cannot be transferred are skipped, and the reason is part of the result.
	 */
	@Transactional
	public TransferResult transfer(final String fromUuid, final User target, final Collection<Long> relatableIds) {
		final Set<Long> owned = findResponsibleIds(fromUuid);
		final List<Relatable> transferred = new ArrayList<>();
		final List<Skipped> skipped = new ArrayList<>();
		for (final Long id : relatableIds) {
			final Relatable relatable = owned.contains(id)
					? relatableService.findById(id).filter(found -> !found.isDeleted()).orElse(null)
					: null;
			if (relatable == null) {
				skipped.add(new Skipped(id, "The user is not responsible for it, or it does not exist"));
			} else if (!TRANSFERABLE.contains(relatable.getRelationType())) {
				skipped.add(new Skipped(id, "The responsibility for this kind of resource cannot be transferred"));
			} else {
				transferResponsibility(relatable, fromUuid, target);
				transferred.add(relatable);
			}
		}
		return new TransferResult(transferred, skipped);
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
				final Task relatedTask = relationService.findAllRelatedTo(document).stream()
						.filter(related -> related.getRelationType() == RelationType.TASK
								&& related.getProperties().stream().anyMatch(property -> ASSOCIATED_DOCUMENT_PROPERTY.equals(property.getKey())))
						.findFirst()
						.map(Task.class::cast)
						.orElse(null);
				document.setResponsibleUser(target);
				documentService.update(document, relatedTask != null && Boolean.TRUE.equals(relatedTask.getIncludeInReport()));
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
