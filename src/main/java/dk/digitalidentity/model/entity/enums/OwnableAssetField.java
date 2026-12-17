package dk.digitalidentity.model.entity.enums;

import dk.digitalidentity.model.entity.AbstractLink;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.modules.AssetField;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The fields on an asset's general tab that a source system can maintain, so they cannot be changed here. */
public enum OwnableAssetField {
	NAME(null, asset -> text(asset.getName())),
	ASSET_TYPE(AssetField.ASSET_TYPE, asset -> id(asset.getAssetType())),
	DESCRIPTION(AssetField.DESCRIPTION, asset -> text(asset.getDescription())),
	RESPONSIBLE_USERS(AssetField.RESPONSIBLE_USERS, asset -> uuids(asset.getResponsibleUsers())),
	MANAGERS(AssetField.MANAGERS, asset -> uuids(asset.getManagers())),
	OPERATION_RESPONSIBLE_USERS(AssetField.OPERATION_RESPONSIBLE_USERS, asset -> uuids(asset.getOperationResponsibleUsers())),
	// Unlike the other lists, the asset does not start out with an empty one
	DEPARTMENTS(AssetField.DEPARTMENTS, asset -> asset.getDepartments() == null ? Set.of() : asset.getDepartments().stream().map(OrganisationUnit::getUuid).collect(Collectors.toSet())),
	SUPPLIER(AssetField.SUPPLIER, asset -> asset.getSupplier() == null ? null : asset.getSupplier().getId()),
	ACTIVE(AssetField.ACTIVE, Asset::isActive),
	CRITICALITY(AssetField.CRITICALITY, Asset::getCriticality),
	ASSET_STATUS(AssetField.ASSET_STATUS, Asset::getAssetStatus),
	ASSET_CATEGORY(AssetField.ASSET_CATEGORY, asset -> id(asset.getAssetCategory())),
	SOCIALLY_CRITICAL(AssetField.SOCIALLY_CRITICAL, Asset::isSociallyCritical),
	AI_STATUS(AssetField.AI_STATUS, Asset::getAiStatus),
	EMERGENCY_PLAN_LINK(AssetField.EMERGENCY_PLAN_LINK, asset -> text(asset.getEmergencyPlanLink())),
	RE_ESTABLISHMENT_PLAN_LINK(AssetField.RE_ESTABLISHMENT_PLAN_LINK, asset -> text(asset.getReEstablishmentPlanLink())),
	CONTRACT_LINK(AssetField.CONTRACT_LINK, asset -> text(asset.getContractLink())),
	CONTRACT_DATE(AssetField.CONTRACT_DATE, Asset::getContractDate),
	CONTRACT_TERMINATION(AssetField.CONTRACT_TERMINATION, Asset::getContractTermination),
	TERMINATION_NOTICE(AssetField.TERMINATION_NOTICE, asset -> text(asset.getTerminationNotice())),
	ARCHIVE(AssetField.ARCHIVE, Asset::getArchive),
	// normalized, so a link stored before the scheme rule counts as unchanged when it is sent back as read
	PRODUCT_LINKS(AssetField.PRODUCT_LINKS, asset -> asset.getProductLinks().stream().map(link -> AbstractLink.withScheme(link.getUrl())).toList());

	private final AssetField assetField;
	private final Function<Asset, Object> value;

	OwnableAssetField(final AssetField assetField, final Function<Asset, Object> value) {
		this.assetField = assetField;
		this.value = value;
	}

	/** The key of the field on the asset page. */
	public String key() {
		return assetField == null ? "name" : assetField.getKey();
	}

	/** The values to compare, to tell whether a change touched a field. */
	public static Map<OwnableAssetField, Object> valuesOf(final Asset asset) {
		final Map<OwnableAssetField, Object> values = new EnumMap<>(OwnableAssetField.class);
		for (final OwnableAssetField field : values()) {
			values.put(field, field.value.apply(asset));
		}
		return values;
	}

	// An empty field may be stored as either null or an empty string
	private static String text(final String text) {
		return StringUtils.hasText(text) ? text : null;
	}

	private static Long id(final ChoiceValue value) {
		return value == null ? null : value.getId();
	}

	private static Set<String> uuids(final Collection<User> users) {
		return users.stream().map(User::getUuid).collect(Collectors.toSet());
	}
}
