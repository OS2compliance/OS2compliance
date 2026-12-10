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
	RESPONSIBLE_USERS(Tab.GENERAL, "responsibleUsers", "Systemejer", FieldLock.ACCESS, "systemejer", "ownedByUsers"),
	ASSET_TYPE(Tab.GENERAL, "assetType", "Systemtype", FieldLock.REQUIRED, "type", "assetType"),
	SUPPLIER(Tab.GENERAL, "supplier", "Leverandør", FieldLock.REQUIRED, "leverandør", "supplier"),
	MANAGERS(Tab.GENERAL, "managers", "Systemansvarlig", FieldLock.ACCESS, "systemansvarlig", "responsibleUsers"),
	DEPARTMENTS(Tab.GENERAL, "departments", "Ansvarlige forvaltninger"),
	ASSET_STATUS(Tab.GENERAL, "assetStatus", "Status", FieldLock.REQUIRED, "status", "assetStatus"),
	ASSET_CATEGORY(Tab.GENERAL, "assetCategory", "Kategori"),
	DESCRIPTION(Tab.GENERAL, "description", "Beskrivelse"),
	OPERATION_RESPONSIBLE_USERS(Tab.GENERAL, "operationResponsibleUsers", "Driftsansvarlig", null, "operationResponsible", "operationResponsibleUsers"),
	ACTIVE(Tab.GENERAL, "active", "Aktiv/Inaktiv", FieldLock.REQUIRED, "asset", null),

	// Generelt - column 2
	PRODUCT_LINKS(Tab.GENERAL, "productLinks", "Referencer/links", null, null, null),
	CRITICALITY(Tab.GENERAL, "criticality", "Kritikalitet", FieldLock.CALCULATION),
	SOCIALLY_CRITICAL(Tab.GENERAL, "sociallyCritical", "Samfundskritisk"),
	// The AI assessment can only be made when the asset is registered as using AI
	AI_STATUS(Tab.GENERAL, "aiStatus", "Anvender løsningen AI?", FieldLock.CALCULATION),
	EMERGENCY_PLAN_LINK(Tab.GENERAL, "emergencyPlanLink", "Nødplan", null, null, null),
	RE_ESTABLISHMENT_PLAN_LINK(Tab.GENERAL, "reEstablishmentPlanLink", "Reetableringsplan", null, null, null),
	CONTRACT_LINK(Tab.GENERAL, "contractLink", "Kontrakt", null, null, null),
	CONTRACT_DATE(Tab.GENERAL, "contractDate", "Kontraktdato"),
	CONTRACT_TERMINATION(Tab.GENERAL, "contractTermination", "Kontraktophør"),
	TERMINATION_NOTICE(Tab.GENERAL, "terminationNotice", "Opsigelsesvarsel"),
	ARCHIVE(Tab.GENERAL, "archive", "Systemet skal arkiveres"),

	// Databehandling and Tilsyn - the agreement is shown on both tabs and hidden on both by the same key
	DATA_PROCESSING_AGREEMENT_STATUS(Tab.DATA_PROCESSING, "dataProcessingAgreementStatus", "Er der indgået en databehandleraftale (vises også under Tilsyn)"),
	DATA_PROCESSING_AGREEMENT_DATE(Tab.DATA_PROCESSING, "dataProcessingAgreementDate", "Databehandleraftale dato (vises også under Tilsyn)"),
	DATA_PROCESSING_AGREEMENT_LINK(Tab.DATA_PROCESSING, "dataProcessingAgreementLink", "Databehandleraftale link (vises også under Tilsyn)", null, null, null),

	// Databehandling - the data processing fragment is shared with registers, RegisterField uses the same keys
	DATA_PROCESSING_AGREEMENT_REMARKS(Tab.DATA_PROCESSING, "dataProcessingAgreementRemarks", "Bemærkninger til databehandleraftalen", null, null, null),
	ACCESS_WHO(Tab.DATA_PROCESSING, "accessWhoIdentifiers", "Hvem har adgang til personoplysningerne", null, null, null),
	ACCESS_COUNT(Tab.DATA_PROCESSING, "accessCountIdentifier", "Hvor mange har adgang til personoplysningerne", null, null, null),
	PERSON_COUNT(Tab.DATA_PROCESSING, "personCountIdentifier", "Hvor mange behandles der personoplysninger om", null, null, null),
	TYPES_OF_PERSONAL_INFORMATION_FREETEXT(Tab.DATA_PROCESSING, "typesOfPersonalInformationFreetext", "Note om personoplysninger", null, null, null),
	REGISTERED_CATEGORIES(Tab.DATA_PROCESSING, "registeredCategories", "Kategorier af registrerede og typer af personoplysninger", null, null, null),
	STORAGE_TIME(Tab.DATA_PROCESSING, "storageTimeIdentifiers", "Forventede slettefrister", null, null, null),
	DELETION_APPLIES_TO_ALL(Tab.DATA_PROCESSING, "deletionAppliesToAll", "Gælder slettefristerne for hele behandlingen", null, null, null),
	ELABORATION(Tab.DATA_PROCESSING, "elaboration", "Uddybning af slettefrister", null, null, null),
	DELETION_PROCEDURE(Tab.DATA_PROCESSING, "deletionProcedure", "Er der udarbejdet en sletteprocedure", null, null, null),
	DELETION_PROCEDURE_LINK(Tab.DATA_PROCESSING, "deletionProcedureLink", "Link til sletteprocedure", null, null, null),
	USER_MANAGEMENT_PROCEDURE(Tab.DATA_PROCESSING, "userManagementProcedure", "Er der udarbejdet en procedure for brugerstyring", null, null, null),
	USER_MANAGEMENT_PROCEDURE_LINK(Tab.DATA_PROCESSING, "userManagementProcedureLink", "Link til procedure for brugerstyring", null, null, null),
	LOGGING_PROCEDURE(Tab.DATA_PROCESSING, "loggingProcedure", "Er der udarbejdet en procedure for logning", null, null, null),
	LOGGING_PROCEDURE_LINK(Tab.DATA_PROCESSING, "loggingProcedureLink", "Link til procedure for logning", null, null, null),

	// Tilsyn - responsible, model and interval create and assign the oversight tasks (AssetOversightService)
	OVERSIGHT_RESPONSIBLE_USER(Tab.OVERSIGHT, "oversightResponsibleUser", "Tilsynsansvarlig", FieldLock.DRIVES_TASKS, null, null),
	SUPERVISORY_MODEL(Tab.OVERSIGHT, "supervisoryModel", "Valg af tilsynsmodel", FieldLock.DRIVES_TASKS, null, null),
	ADDITIONAL_SUPERVISORY_MODELS(Tab.OVERSIGHT, "additionalSupervisoryModels", "Yderligere tilsynsmodeller", null, null, null),
	NEXT_INSPECTION(Tab.OVERSIGHT, "nextInspection", "Hyppighed for tilsyn", FieldLock.DRIVES_TASKS, null, null),
	NEXT_INSPECTION_DATE(Tab.OVERSIGHT, "nextInspectionDate", "Næste tilsyn", FieldLock.DRIVES_TASKS, null, null),

	// DPIA - the opt-out gives the DPIA status in the overview (AssetMapper)
	DPIA_OPT_OUT(Tab.DPIA, "dpiaOptOut", "DPIA fravalgt", FieldLock.CALCULATION, null, null),
	DPIA_OPT_OUT_REASON(Tab.DPIA, "dpiaOptOutReason", "Begrundelse for fravalg af DPIA", null, null, null),

	// TIA - keys are prefixed, the TIA has fields named like the data processing ones.
	// Opt-out and assessment give the TIA status in the overview (AssetMapper), and the assessment is required on save.
	TIA_OPT_OUT(Tab.TIA, "tiaOptOut", "TIA fravalgt", FieldLock.CALCULATION, null, null),
	TIA_OPT_OUT_REASON(Tab.TIA, "tiaOptOutReason", "Begrundelse for fravalg af TIA", null, null, null),
	TIA_LINK(Tab.TIA, "tiaLink", "TIA-link", null, null, null),
	TIA_INFORMATION_TYPES(Tab.TIA, "tiaInformationTypes", "Typer af personoplysninger der overføres", null, null, null),
	TIA_REGISTERED_CATEGORIES(Tab.TIA, "tiaRegisteredCategories", "Kategorier af registrerede der overføres", null, null, null),
	TIA_FORWARD_INFORMATION(Tab.TIA, "tiaForwardInformationToOtherSuppliers", "Sendes oplysningerne videre til andre leverandører", null, null, null),
	TIA_EXPECTED_TRANSFER_DURATION(Tab.TIA, "tiaExpectedTransferDuration", "Hvor længe påregnes overførslen at finde sted", null, null, null),
	TIA_TRANSFER_CASE_DESCRIPTION(Tab.TIA, "tiaTransferCaseDescription", "I hvilke tilfælde sker overførsel af data", null, null, null),
	TIA_ACCESS_TYPE(Tab.TIA, "tiaAccessType", "Hvilken adgang gives til data", null, null, null),
	TIA_TECHNICAL_SECURITY_MEASURES(Tab.TIA, "tiaTechnicalSecurityMeasures", "Tekniske sikkerhedsforanstaltninger", null, null, null),
	TIA_ORGANIZATIONAL_SECURITY_MEASURES(Tab.TIA, "tiaOrganizationalSecurityMeasures", "Organisatoriske sikkerhedsforanstaltninger", null, null, null),
	TIA_CONTRACTUAL_SECURITY_MEASURES(Tab.TIA, "tiaContractualSecurityMeasures", "Kontraktuelle sikkerhedsforanstaltninger", null, null, null),
	TIA_CONCLUSION(Tab.TIA, "tiaConclusion", "Konklusion", null, null, null),
	TIA_ASSESSMENT(Tab.TIA, "tiaAssessment", "Vurdering", FieldLock.CALCULATION, null, null),
	TIA_ACCEPTED_COMMENT(Tab.TIA, "tiaAcceptedComment", "Bemærkning til godkendelse", null, null, null);

	/** The tabs of the asset detail page, the groups on the settings page. */
	private static final class Tab {
		static final String GENERAL = "Generelt";
		static final String DATA_PROCESSING = "Databehandling";
		static final String OVERSIGHT = "Tilsyn";
		static final String DPIA = "DPIA";
		static final String TIA = "TIA";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	AssetField(String group, String key, String label) { this(group, key, label, null, key, key); }
	AssetField(String group, String key, String label, FieldLock lock) { this(group, key, label, lock, key, key); }
	AssetField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
