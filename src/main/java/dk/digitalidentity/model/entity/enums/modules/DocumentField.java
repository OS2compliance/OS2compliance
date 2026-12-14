package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the document detail page and in the create dialog.
 * <p>
 * Grid column ids: columns without an explicit id get one from gridjs, derived from the column name with the
 * first word lower cased ("Næste revidering" -> "næsteRevidering"). Note that the grid column is spelled
 * "Dokumentype". Excel fields are field names on DocumentDTO.
 */
@Getter
public enum DocumentField implements ConfigurableField {
	// Generelt
	NAME(Group.GENERAL, "name", "Titel", FieldLock.REQUIRED, "titel", "name"),
	DOCUMENT_TYPE(Group.GENERAL, "documentType", "Dokumenttype", FieldLock.REQUIRED, "dokumentype", "documentType"),
	DESCRIPTION(Group.GENERAL, "description", "Beskrivelse", null, null, null),
	VERSION(Group.GENERAL, "documentVersion", "Version", null, null, null),
	STATUS(Group.GENERAL, "status", "Status", FieldLock.REQUIRED, "status", "status"),
	LINK(Group.GENERAL, "link", "Link", null, null, null),
	// the revision interval, the year wheel and the revision date create and schedule the revision tasks
	REVISION_INTERVAL(Group.GENERAL, "revisionInterval", "Revideringsfrekvens", FieldLock.DRIVES_TASKS, null, null),
	INCLUDE_IN_YEAR_WHEEL(Group.GENERAL, "includeInYearWheel", "Indgås i årshjulet", FieldLock.DRIVES_TASKS, null, null),
	NEXT_REVISION(Group.GENERAL, "nextRevision", "Revideringsdato", FieldLock.DRIVES_TASKS, "næsteRevidering", "nextRevision"),
	// the responsible user decides who may edit the document
	RESPONSIBLE_USER(Group.GENERAL, "responsibleUser", "Ansvarlig", FieldLock.ACCESS, "ansvarlig", "responsibleUser"),
	RESPONSIBLE_OU(Group.GENERAL, "responsibleOu", "Afdeling", null, "afdeling", "responsibleOu"),
	DEPARTMENT(Group.GENERAL, "department", "Forvaltning", null, "forvaltning", "department"),

	// Relations and tags on the detail page
	RELATIONS(Group.RELATIONS, "relations", "Relationer", null, null, null),
	TAGS(Group.RELATIONS, "tags", "Tags", null, "tags", null);

	/** The groups on the settings page. */
	private static final class Group {
		static final String GENERAL = "Generelt";
		static final String RELATIONS = "Relationer og tags";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	DocumentField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
