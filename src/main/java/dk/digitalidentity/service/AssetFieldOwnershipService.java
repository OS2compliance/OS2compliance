package dk.digitalidentity.service;

import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.dao.AssetFieldOwnerDao;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetFieldOwner;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.model.entity.enums.OwnableAssetField.AI_STATUS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.ARCHIVE;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.CONTRACT_DATE;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.CONTRACT_TERMINATION;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.CRITICALITY;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.DESCRIPTION;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.MANAGERS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.NAME;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.OPERATION_RESPONSIBLE_USERS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.PRODUCT_LINKS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.RESPONSIBLE_USERS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.SUPPLIER;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.TERMINATION_NOTICE;

@Service
@RequiredArgsConstructor
public class AssetFieldOwnershipService {
	// The fields the asset form locks for an asset from OS2kitos
	private static final Set<OwnableAssetField> KITOS_OWNED = EnumSet.of(SUPPLIER, PRODUCT_LINKS, OPERATION_RESPONSIBLE_USERS,
			RESPONSIBLE_USERS, MANAGERS, DESCRIPTION, AI_STATUS, CONTRACT_DATE, CONTRACT_TERMINATION, TERMINATION_NOTICE);

	private final AssetFieldOwnerDao assetFieldOwnerDao;
	private final ApiClientDao apiClientDao;
	private final AssetService assetService;

	public sealed interface FieldOwner permits Kitos, Client {
		String name();
	}

	/** unlinked: the link to OS2kitos has been removed, but its fields stay locked. */
	public record Kitos(boolean unlinked) implements FieldOwner {
		@Override
		public String name() {
			return "OS2kitos";
		}
	}

	/** iconPath: null without an icon. */
	public record Client(long apiClientId, String name, String iconPath) implements FieldOwner {
		static Client of(final ApiClient apiClient) {
			return new Client(apiClient.getId(), apiClient.getName(), ApiClientService.iconPath(apiClient));
		}
	}

	/** The API clients maintaining fields of each asset. */
	public Map<Long, Set<Client>> clients(final Collection<Long> assetIds) {
		if (assetIds.isEmpty()) {
			return Map.of();
		}
		return assetFieldOwnerDao.findByAssetIdIn(assetIds).stream()
				.collect(Collectors.groupingBy(AssetFieldOwner::getAssetId,
						Collectors.mapping(claim -> Client.of(claim.getApiClient()), Collectors.toSet())));
	}

	/** The fields locked in OS2compliance of each asset, by who maintains them. */
	public Map<Long, Map<OwnableAssetField, FieldOwner>> owners(final Collection<Asset> assets) {
		if (assets.isEmpty()) {
			return Map.of();
		}
		final Map<Long, List<AssetFieldOwner>> claims = assetFieldOwnerDao.findByAssetIdIn(assets.stream().map(Asset::getId).toList()).stream()
				.collect(Collectors.groupingBy(AssetFieldOwner::getAssetId));
		final Map<Long, Map<OwnableAssetField, FieldOwner>> owners = new HashMap<>();
		for (final Asset asset : assets) {
			final Map<OwnableAssetField, FieldOwner> assetOwners = kitosOwners(asset);
			final Set<OwnableAssetField> writtenByKitos = writtenByKitos(asset);
			claims.getOrDefault(asset.getId(), List.of()).stream()
					.filter(claim -> !writtenByKitos.contains(claim.getField()))
					.forEach(claim -> assetOwners.putIfAbsent(claim.getField(), Client.of(claim.getApiClient())));
			owners.put(asset.getId(), assetOwners);
		}
		return owners;
	}

	public Map<OwnableAssetField, FieldOwner> lockedForCurrentUser(final Asset asset) {
		return lockedForCurrentUser(List.of(asset)).get(asset.getId());
	}

	/** The fields of each asset the current user cannot change, where an API client may change those it maintains itself. */
	public Map<Long, Map<OwnableAssetField, FieldOwner>> lockedForCurrentUser(final Collection<Asset> assets) {
		final Map<Long, Map<OwnableAssetField, FieldOwner>> owners = owners(assets);
		return SecurityUtil.getApiClient()
				.map(client -> owners.entrySet().stream()
						.collect(Collectors.toMap(Map.Entry::getKey, entry -> lockedForApiClient(entry.getValue(), client.id()))))
				.orElse(owners);
	}

	/** The fields an API client can neither change nor maintain, because another system maintains them. */
	public static Map<OwnableAssetField, FieldOwner> lockedForApiClient(final Map<OwnableAssetField, FieldOwner> owners, final long apiClientId) {
		final Map<OwnableAssetField, FieldOwner> locked = new EnumMap<>(OwnableAssetField.class);
		owners.forEach((field, owner) -> {
			if (!(owner instanceof Client client && client.apiClientId() == apiClientId)) {
				locked.put(field, owner);
			}
		});
		return locked;
	}

	/** The locked fields, and those OS2kitos writes though they can be changed. */
	public Map<OwnableAssetField, FieldOwner> unclaimable(final Asset asset, final Map<OwnableAssetField, FieldOwner> locked) {
		final Map<OwnableAssetField, FieldOwner> unclaimable = new EnumMap<>(OwnableAssetField.class);
		unclaimable.putAll(locked);
		final Kitos kitos = new Kitos(assetService.isOldKitos(asset));
		writtenByKitos(asset).forEach(field -> unclaimable.putIfAbsent(field, kitos));
		return unclaimable;
	}

	private Map<OwnableAssetField, FieldOwner> kitosOwners(final Asset asset) {
		final Map<OwnableAssetField, FieldOwner> owners = new EnumMap<>(OwnableAssetField.class);
		final Kitos kitos = new Kitos(assetService.isOldKitos(asset));
		if (assetService.isKitosLinked(asset)) {
			KITOS_OWNED.forEach(field -> owners.put(field, kitos));
		}
		if (hasProperty(asset, KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY)) {
			owners.put(OwnableAssetField.ACTIVE, kitos);
		}
		return owners;
	}

	// The synchronization with OS2kitos writes them, though the asset form leaves them editable
	private static Set<OwnableAssetField> writtenByKitos(final Asset asset) {
		final Set<OwnableAssetField> written = EnumSet.noneOf(OwnableAssetField.class);
		if (hasProperty(asset, KitosConstants.KITOS_UUID_PROPERTY_KEY)) {
			written.add(NAME);
		}
		if (hasProperty(asset, KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY)) {
			written.add(CRITICALITY);
			written.add(ARCHIVE);
		}
		return written;
	}

	private static boolean hasProperty(final Asset asset, final String key) {
		return asset.getProperties().stream().anyMatch(property -> property.getKey().equals(key));
	}

	/** Makes the API client maintain exactly the given fields, releasing the rest. */
	@Transactional
	public void maintain(final Asset asset, final long apiClientId, final Set<OwnableAssetField> fields) {
		final List<AssetFieldOwner> current = assetFieldOwnerDao.findByAssetIdIn(List.of(asset.getId())).stream()
				.filter(claim -> claim.getApiClient().getId() == apiClientId)
				.toList();
		assetFieldOwnerDao.deleteAll(current.stream().filter(claim -> !fields.contains(claim.getField())).toList());
		final Set<OwnableAssetField> kept = current.stream().map(AssetFieldOwner::getField).collect(Collectors.toSet());
		final ApiClient apiClient = apiClientDao.getReferenceById(apiClientId);
		assetFieldOwnerDao.saveAll(fields.stream()
				.filter(field -> !kept.contains(field))
				.map(field -> AssetFieldOwner.builder().assetId(asset.getId()).field(field).apiClient(apiClient).build())
				.toList());
	}
}
