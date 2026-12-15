package dk.digitalidentity.model.entity.enums;

import dk.digitalidentity.model.entity.AbstractLink;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.User;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The fields on an asset's general tab that a source system can maintain, so they cannot be changed here. */
public enum OwnableAssetField {
	NAME(asset -> text(asset.getName())),
	ASSET_TYPE(asset -> id(asset.getAssetType())),
	DESCRIPTION(asset -> text(asset.getDescription())),
	RESPONSIBLE_USERS(asset -> uuids(asset.getResponsibleUsers())),
	MANAGERS(asset -> uuids(asset.getManagers())),
	OPERATION_RESPONSIBLE_USERS(asset -> uuids(asset.getOperationResponsibleUsers())),
	// Unlike the other lists, the asset does not start out with an empty one
	DEPARTMENTS(asset -> asset.getDepartments() == null ? Set.of() : asset.getDepartments().stream().map(OrganisationUnit::getUuid).collect(Collectors.toSet())),
	SUPPLIER(asset -> asset.getSupplier() == null ? null : asset.getSupplier().getId()),
	ACTIVE(Asset::isActive),
	CRITICALITY(Asset::getCriticality),
	ASSET_STATUS(Asset::getAssetStatus),
	ASSET_CATEGORY(asset -> id(asset.getAssetCategory())),
	SOCIALLY_CRITICAL(Asset::isSociallyCritical),
	AI_STATUS(Asset::getAiStatus),
	EMERGENCY_PLAN_LINK(asset -> text(asset.getEmergencyPlanLink())),
	RE_ESTABLISHMENT_PLAN_LINK(asset -> text(asset.getReEstablishmentPlanLink())),
	CONTRACT_LINK(asset -> text(asset.getContractLink())),
	CONTRACT_DATE(Asset::getContractDate),
	CONTRACT_TERMINATION(Asset::getContractTermination),
	TERMINATION_NOTICE(asset -> text(asset.getTerminationNotice())),
	ARCHIVE(Asset::getArchive),
	PRODUCT_LINKS(asset -> asset.getProductLinks().stream().map(AbstractLink::getUrl).toList());

	private final Function<Asset, Object> value;

	OwnableAssetField(final Function<Asset, Object> value) {
		this.value = value;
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
