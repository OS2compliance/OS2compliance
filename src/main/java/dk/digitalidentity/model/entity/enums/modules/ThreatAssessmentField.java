package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the risk assessment (threat assessment) detail page.
 * <p>
 * Left out: the assessment matrix itself (not relevant, probability, the consequences, risk handling method and
 * residual risk). The risk scores are calculated from it, and hiding a column would break the table.
 * <p>
 * None of the fields that can be hidden is a column in the overview or the Excel export.
 */
@Getter
public enum ThreatAssessmentField implements ConfigurableField {
	// Stamdata - the edit dialog and the page header
	TYPE(Group.MASTER_DATA, "threatAssessmentType", "Type", FieldLock.REQUIRED, "type", "type"),
	ELEMENT(Group.MASTER_DATA, "element", "Aktiver, behandlingsaktivitet eller leverandør", FieldLock.REQUIRED, "entitet", "relatedAssetsAndRegisters"),
	NAME(Group.MASTER_DATA, "name", "Titel", FieldLock.REQUIRED, null, "name"),
	THREAT_CATALOGS(Group.MASTER_DATA, "threatCatalogs", "Trusselskataloger", FieldLock.CALCULATION, "trusselskataloger", "threatCatalogs"),
	// the risk owner may edit the assessment (RelatableService.isThreatAssessmentOwner)
	RESPONSIBLE_USER(Group.MASTER_DATA, "responsibleUser", "Risikoejer", FieldLock.ACCESS, "risikoejer", "responsibleUser"),
	RESPONSIBLE_OU(Group.MASTER_DATA, "responsibleOu", "Fagområde", FieldLock.REQUIRED, "fagområde", "responsibleOU"),
	// decides which consequence columns the matrix has
	CONSEQUENCE_SCOPES(Group.MASTER_DATA, "consequenceScopes", "Vurdering for den registrerede, organisationen og samfundet", FieldLock.CALCULATION, null, null),
	PRESENT_AT_MEETING(Group.MASTER_DATA, "presentAtMeeting", "Tilstede på møde", null, null, null),

	// Revision - creates the revision task
	NEXT_REVISION(Group.REVISION, "nextRevision", "Revideringsdato", FieldLock.DRIVES_TASKS, null, null),
	REVISION_INTERVAL(Group.REVISION, "revisionInterval", "Revideringsfrekvens", FieldLock.DRIVES_TASKS, null, null),

	// Trusler - the text rows under each threat in the matrix
	PROBLEM(Group.THREATS, "problem", "Problemstilling", null, null, null),
	RELATED_PRECAUTIONS(Group.THREATS, "relatedPrecautions", "Eksisterende foranstaltninger", null, null, null),
	ADDITIONAL_MEASURES(Group.THREATS, "additionalMeasures", "Supplerende bemærkninger til foranstaltninger", null, null, null),
	ELABORATION(Group.THREATS, "elaboration", "Uddybning af risikohåndtering", null, null, null),

	// Øvrigt
	COMMENT(Group.OTHER, "comment", "Kommentar", null, null, null);

	/** The groups on the settings page. */
	private static final class Group {
		static final String MASTER_DATA = "Stamdata";
		static final String REVISION = "Revision";
		static final String THREATS = "Trusler";
		static final String OTHER = "Øvrigt";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	ThreatAssessmentField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
