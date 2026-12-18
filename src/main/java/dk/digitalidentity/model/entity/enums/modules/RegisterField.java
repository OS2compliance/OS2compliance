package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the register detail page.
 * <p>
 * Grid column ids: columns without an explicit id get one from gridjs, derived from the column name with the
 * first word lower cased ("Afdeling" -> "afdeling"). Excel fields are field names on RegisterDTO.
 * <p>
 * Left out: the KLE tab only shows reference data, and the consequence assessment is an assessment,
 * like the AI and measures tabs on assets.
 */
@Getter
public enum RegisterField implements ConfigurableField {
	// Generelt
	DESCRIPTION(Tab.GENERAL, "description", "Beskrivelse", null, null, null),
	KLE_MAIN_GROUPS(Tab.GENERAL, "mainGroups", "KLE Hovedgrupper", null, null, null),
	KLE_GROUPS(Tab.GENERAL, "groups", "KLE Grupper", null, null, null),
	KLE_SUBJECTS(Tab.GENERAL, "subjects", "KLE Emner", null, null, null),
	STATUS(Tab.GENERAL, "status", "Status", FieldLock.REQUIRED, "status", "status"),
	CRITICALITY(Tab.GENERAL, "criticality", "Kritikalitet", FieldLock.CALCULATION, null, null),
	EMERGENCY_PLAN_LINK(Tab.GENERAL, "emergencyPlanLink", "Nødplan", null, null, null),
	DEPARTMENTS(Tab.GENERAL, "departments", "Ansvarlige forvaltninger", null, "forvaltning", null),
	RESPONSIBLE_OUS(Tab.GENERAL, "responsibleOus", "Ansvarlige afdelinger", null, "afdeling", "responsibleOUs"),
	// both user fields decide who may edit the register (RegisterService.isResponsibleFor)
	RESPONSIBLE_USERS(Tab.GENERAL, "responsibleUsers", "Behandlingsansvarlige", FieldLock.ACCESS, "kontakt", null),
	CUSTOM_RESPONSIBLE_USERS(Tab.GENERAL, "customResponsibleUsers", "Ansvarlig for udfyldelse (kan være omdøbt)", FieldLock.ACCESS, null, null),
	INFORMATION_RESPONSIBLE(Tab.GENERAL, "informationResponsible", "Hvem er ansvarlig for behandling af personoplysningerne", null, null, null),
	REGISTER_REGARDING(Tab.GENERAL, "registerRegarding", "Fortegnelse over behandlingsaktivitet angående", null, null, null),
	SECURITY_PRECAUTIONS(Tab.GENERAL, "securityPrecautions", "Sikkerhedsforanstaltninger", null, null, null),

	// Formål & Lovhjemmel
	PURPOSE(Tab.PURPOSE, "purpose", "Beskriv formålet med behandlingsaktiviteten", null, null, null),
	RELEVANT_LEGAL_REFERENCES(Tab.PURPOSE, "relevantLegalReferences", "Relevante lovhenvisninger", null, null, null),
	OTHER_LEGAL_REFERENCES(Tab.PURPOSE, "otherLegalReferences", "Øvrige lovhenvisninger", null, null, null),
	GDPR_CHOICES(Tab.PURPOSE, "gdprChoices", "GDPR lovhjemmel", null, null, null),
	CONSENT(Tab.PURPOSE, "consent", "Beskriv hvor samtykket opbevares", null, null, null),
	SUPPLEMENTAL_LEGAL_BASIS(Tab.PURPOSE, "supplementalLegalBasis", "Supplerende retsgrundlag", null, null, null),
	INFORMATION_OBLIGATION(Tab.PURPOSE, "informationObligation", "Opfyldes oplysningspligten", null, null, null),
	INFORMATION_OBLIGATION_DESC(Tab.PURPOSE, "informationObligationDesc", "Beskriv hvordan oplysningspligten opfyldes", null, null, null),
	PURPOSE_NOTES(Tab.PURPOSE, "purposeNotes", "Noter", null, null, null),

	// Databehandling - the data processing fragment is shared with assets, so the keys are the same as in AssetField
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
	LOGGING_PROCEDURE_LINK(Tab.DATA_PROCESSING, "loggingProcedureLink", "Link til procedure for logning", null, null, null);

	/** The tabs of the register detail page, the groups on the settings page. */
	private static final class Tab {
		static final String GENERAL = "Generelt";
		static final String PURPOSE = "Formål & Lovhjemmel";
		static final String DATA_PROCESSING = "Databehandling";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	RegisterField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
