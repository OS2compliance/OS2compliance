package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the asset detail page.
 * <p>
 * Grid column ids: columns without an explicit id get one from gridjs, derived from the column name with the
 * first word lower cased ("Systemansvarlig" -> "systemansvarlig"). Excel fields are field names on AssetDTO.
 * <p>
 * Note the naming on the entity: responsibleUsers is "Systemejer" and managers is "Systemansvarlig".
 */
@Getter
public enum AssetField implements ConfigurableField {
	// Generelt - column 1
	RESPONSIBLE_USERS("responsibleUsers", "Systemejer", FieldLock.ACCESS, "systemejer", "ownedByUsers"),
	ASSET_TYPE("assetType", "Systemtype", FieldLock.REQUIRED, "type", "assetType"),
	SUPPLIER("supplier", "Leverandør", FieldLock.REQUIRED, "leverandør", "supplier"),
	MANAGERS("managers", "Systemansvarlig", FieldLock.ACCESS, "systemansvarlig", "responsibleUsers"),
	DEPARTMENTS("departments", "Ansvarlige forvaltninger"),
	ASSET_STATUS("assetStatus", "Status", FieldLock.REQUIRED, "status", "assetStatus"),
	ASSET_CATEGORY("assetCategory", "Kategori"),
	DESCRIPTION("description", "Beskrivelse"),
	OPERATION_RESPONSIBLE_USERS("operationResponsibleUsers", "Driftsansvarlig", null, "operationResponsible", "operationResponsibleUsers"),
	ACTIVE("active", "Aktiv/Inaktiv", FieldLock.REQUIRED, "asset", null),

	// Generelt - column 2
	PRODUCT_LINKS("productLinks", "Referencer/links", null, null, null),
	CRITICALITY("criticality", "Kritikalitet", FieldLock.CALCULATION),
	SOCIALLY_CRITICAL("sociallyCritical", "Samfundskritisk"),
	// The AI assessment can only be made when the asset is registered as using AI
	AI_STATUS("aiStatus", "Anvender løsningen AI?", FieldLock.CALCULATION),
	EMERGENCY_PLAN_LINK("emergencyPlanLink", "Nødplan", null, null, null),
	RE_ESTABLISHMENT_PLAN_LINK("reEstablishmentPlanLink", "Reetableringsplan", null, null, null),
	CONTRACT_LINK("contractLink", "Kontrakt", null, null, null),
	CONTRACT_DATE("contractDate", "Kontraktdato"),
	CONTRACT_TERMINATION("contractTermination", "Kontraktophør"),
	TERMINATION_NOTICE("terminationNotice", "Opsigelsesvarsel"),
	ARCHIVE("archive", "Systemet skal arkiveres");

	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	AssetField(String key, String label) { this(key, label, null, key, key); }
	AssetField(String key, String label, FieldLock lock) { this(key, label, lock, key, key); }
	AssetField(String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
