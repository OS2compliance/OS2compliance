package dk.digitalidentity.service;

import dk.digitalidentity.dao.AssetFieldOwnerDao;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static dk.digitalidentity.model.entity.enums.OwnableAssetField.AI_STATUS;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.CONTRACT_DATE;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.CONTRACT_TERMINATION;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.DESCRIPTION;
import static dk.digitalidentity.model.entity.enums.OwnableAssetField.MANAGERS;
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
	private final AssetService assetService;

	public sealed interface FieldOwner permits Kitos, Client {
	}

	/** unlinked: the link to OS2kitos has been removed, but its fields stay locked. */
	public record Kitos(boolean unlinked) implements FieldOwner {
	}

	public record Client(long apiClientId, String name) implements FieldOwner {
	}

	/** OS2kitos keeps its fields when an API client maintains the same field. */
	public Map<OwnableAssetField, FieldOwner> owners(final Asset asset) {
		final Map<OwnableAssetField, FieldOwner> owners = new EnumMap<>(OwnableAssetField.class);
		final Kitos kitos = new Kitos(assetService.isOldKitos(asset));
		if (assetService.isKitosLinked(asset)) {
			KITOS_OWNED.forEach(field -> owners.put(field, kitos));
		}
		if (asset.getProperties().stream().anyMatch(p -> p.getKey().equals(KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY))) {
			owners.put(OwnableAssetField.ACTIVE, kitos);
		}
		assetFieldOwnerDao.findByAssetId(asset.getId())
				.forEach(owner -> owners.putIfAbsent(owner.getField(), new Client(owner.getApiClient().getId(), owner.getApiClient().getName())));
		return owners;
	}
}
