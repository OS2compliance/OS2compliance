package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the DPIA (konsekvensanalyse): the create and edit dialogs and the extra information
 * on the detail page.
 * <p>
 * Grid column ids: columns without an explicit id get one from gridjs, derived from the column name with the
 * first word lower cased ("Godkendelsesdato" -> "godkendelsesdato"). Excel fields are field names on DPIAExportDTO.
 * <p>
 * Left out: the screening and the DPIA itself. They are the questions of the analysis, and the status, the
 * screening conclusion and the report are calculated from the answers. The task count and status columns
 * in the overview follow the same calculation and are not fields.
 */
@Getter
public enum DpiaField implements ConfigurableField {
	// without create_all a DPIA may only be created for assets the user is responsible for
	ASSETS(Group.GENERAL, "assets", "Aktiver", FieldLock.ACCESS, null, null),
	NAME(Group.GENERAL, "name", "Titel", FieldLock.REQUIRED, "titel", "name"),
	APPROVAL_DATE(Group.GENERAL, "userUpdatedDate", "Godkendelsesdato", null, "godkendelsesdato", "userUpdatedDate"),
	// the risk owner may edit the DPIA
	RESPONSIBLE_USER(Group.GENERAL, "responsibleUser", "Risikoejer", FieldLock.ACCESS, "risikoejer", "responsibleUserName"),
	RESPONSIBLE_OU(Group.GENERAL, "responsibleOu", "Fagområde", FieldLock.REQUIRED, "fagområde", "responsibleOuName"),

	// Yderligere oplysninger on the detail page
	COMMENT(Group.MORE_INFORMATION, "comment", "Kommentar", null, null, null),
	TAGS(Group.MORE_INFORMATION, "tags", "Tags", null, "tags", "tags");

	/** The groups on the settings page. */
	private static final class Group {
		static final String GENERAL = "Oprettelse og redigering";
		static final String MORE_INFORMATION = "Yderligere oplysninger";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	DpiaField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
