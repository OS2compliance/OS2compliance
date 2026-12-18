package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonValue;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

@Schema(name = "AssetField", description = "A field on the asset's general tab, named as in this API")
public enum AssetFieldEO {
	NAME("name", OwnableAssetField.NAME),
	ASSET_TYPE("assetType", OwnableAssetField.ASSET_TYPE),
	DESCRIPTION("description", OwnableAssetField.DESCRIPTION),
	SYSTEM_OWNERS("systemOwners", OwnableAssetField.RESPONSIBLE_USERS),
	RESPONSIBLE_USERS("responsibleUsers", OwnableAssetField.MANAGERS),
	OPERATION_RESPONSIBLE_USERS("operationResponsibleUsers", OwnableAssetField.OPERATION_RESPONSIBLE_USERS),
	DEPARTMENTS("departments", OwnableAssetField.DEPARTMENTS),
	SUPPLIER("supplier", OwnableAssetField.SUPPLIER),
	ACTIVE("active", OwnableAssetField.ACTIVE),
	CRITICALITY("criticality", OwnableAssetField.CRITICALITY),
	ASSET_STATUS("assetStatus", OwnableAssetField.ASSET_STATUS),
	ASSET_CATEGORY("assetCategory", OwnableAssetField.ASSET_CATEGORY),
	SOCIALLY_CRITICAL("sociallyCritical", OwnableAssetField.SOCIALLY_CRITICAL),
	AI_STATUS("aiStatus", OwnableAssetField.AI_STATUS),
	EMERGENCY_PLAN_LINK("emergencyPlanLink", OwnableAssetField.EMERGENCY_PLAN_LINK),
	RE_ESTABLISHMENT_PLAN_LINK("reEstablishmentPlanLink", OwnableAssetField.RE_ESTABLISHMENT_PLAN_LINK),
	CONTRACT_LINK("contractLink", OwnableAssetField.CONTRACT_LINK),
	CONTRACT_DATE("contractDate", OwnableAssetField.CONTRACT_DATE),
	CONTRACT_TERMINATION("contractTermination", OwnableAssetField.CONTRACT_TERMINATION),
	TERMINATION_NOTICE("terminationNotice", OwnableAssetField.TERMINATION_NOTICE),
	ARCHIVE("archive", OwnableAssetField.ARCHIVE),
	PRODUCT_LINKS("productLinks", OwnableAssetField.PRODUCT_LINKS);

	private static final Map<OwnableAssetField, AssetFieldEO> BY_FIELD = new EnumMap<>(OwnableAssetField.class);

	static {
		Arrays.stream(values()).forEach(eo -> BY_FIELD.put(eo.field, eo));
		if (BY_FIELD.size() != OwnableAssetField.values().length) {
			throw new IllegalStateException("Every ownable asset field needs a name in the API");
		}
	}

	private final String apiName;
	private final OwnableAssetField field;

	AssetFieldEO(final String apiName, final OwnableAssetField field) {
		this.apiName = apiName;
		this.field = field;
	}

	@JsonValue
	public String getApiName() {
		return apiName;
	}

	public OwnableAssetField getField() {
		return field;
	}

	public static AssetFieldEO of(final OwnableAssetField field) {
		return BY_FIELD.get(field);
	}
}
