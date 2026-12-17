package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields of a precaution (foranstaltning): the form and the columns of the overview.
 * <p>
 * The overview columns have explicit ids. Excel fields are component names on
 * PrecautionRestController.PrecautionListExportDTO.
 */
@Getter
public enum PrecautionField implements ConfigurableField {
	NAME(Group.PRECAUTION, "name", "Navn", FieldLock.REQUIRED, "name", "name"),
	DESCRIPTION(Group.PRECAUTION, "description", "Beskrivelse", null, "description", "description"),
	// only a column in the overview: the assets that use the precaution
	ASSETS(Group.PRECAUTION, "assets", "Aktiver", null, "assets", null);

	/** The groups on the settings page. */
	private static final class Group {
		static final String PRECAUTION = "Foranstaltning";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	PrecautionField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
