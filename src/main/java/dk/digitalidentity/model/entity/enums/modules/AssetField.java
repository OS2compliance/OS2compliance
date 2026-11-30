package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

@Getter
public enum AssetField implements ConfigurableField {
	CONTRACT_DATE("contractDate", "kontraktDato"),
	CONTRACT_TERMINATION("contractTermination", "Kontraktens ophør"),
	TERMINATION_NOTICE("terminationNotice", "Opsigelsesvarsel"),
	ASSET_CATEGORY("assetCategory", "Kategori"),
	ARCHIVE("archive", "Arkivering"),
	CRITICALITY("criticality", "Kritikalitet", FieldLock.CALCULATION),
	ASSET_STATUS("assetStatus", "Status", FieldLock.REQUIRED),
	// Systemejer: hedder 'managers' på entiteten og 'ownedByUsers' i DTO'en
	MANAGERS("managers", "Systemejer", null, null, "ownedByUsers"),
	// Felt uden kolonne og uden Excel-felt
	EMERGENCY_PLAN_LINK("emergencyPlanLink", "Nødplan", null, null, null);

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
