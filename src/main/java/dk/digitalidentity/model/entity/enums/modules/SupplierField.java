package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the supplier detail page and in the create/edit form.
 * <p>
 * Grid column ids are the ones gridjs derives from the column name (camel cased, "Antal aktiver" -> "antalAktiver"),
 * except "land" which has an explicit id. Excel fields are component names on SupplierRestController.SupplierGridDTO.
 */
@Getter
public enum SupplierField implements ConfigurableField {
	NAME(Group.DETAILS, "name", "Navn", FieldLock.REQUIRED, "navn", "name"),
	STATUS(Group.DETAILS, "status", "Status", FieldLock.REQUIRED, "status", "status"),
	CVR(Group.DETAILS, "cvr", "CVR"),
	ADDRESS(Group.DETAILS, "address", "Adresse"),
	ZIP(Group.DETAILS, "zip", "Postnummer"),
	CITY(Group.DETAILS, "city", "By"),
	COUNTRY(Group.DETAILS, "country", "Land", null, "land", "country"),
	CONTACT(Group.DETAILS, "contact", "Kontakt"),
	PHONE(Group.DETAILS, "phone", "Telefon"),
	EMAIL(Group.DETAILS, "email", "Mail"),
	DESCRIPTION(Group.DETAILS, "description", "Beskrivelse"),

	// Sections on the Generelt tab
	CONTACTS(Group.SECTIONS, "contacts", "Kontakter"),
	ASSETS(Group.SECTIONS, "assets", "Aktiver", FieldLock.CALCULATION, "antalAktiver", null),
	RISKS(Group.SECTIONS, "risks", "Risikovurderinger"),
	DOCUMENTS(Group.SECTIONS, "documents", "Dokumenter"),
	TASKS(Group.SECTIONS, "tasks", "Opgaver"),
	INCIDENTS(Group.SECTIONS, "incidents", "Hændelser"),
	TAGS(Group.SECTIONS, "tags", "Tags", null, "tags", null),

	// The oversight tab drives the oversight tasks and the last oversight date
	OVERSIGHT(Group.OVERSIGHT, "oversight", "Tilsyn", FieldLock.DRIVES_TASKS, "sidsteTilsyn", "lastOversightDate");

	/** The groups on the settings page. */
	private static final class Group {
		static final String DETAILS = "Generelt";
		static final String SECTIONS = "Relationer på Generelt-fanen";
		static final String OVERSIGHT = "Tilsyn";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	SupplierField(String group, String key, String label) { this(group, key, label, null, null, null); }
	SupplierField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
