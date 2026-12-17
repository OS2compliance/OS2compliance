package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on a requirement of a supporting standard: the columns of the requirement table and
 * the fields in the requirement when it is expanded.
 * <p>
 * Standards have no overview grid and no Excel export, so no field has a grid column or an Excel field.
 * <p>
 * Left out: the security level of the NSIS requirements, which is reference data from the template, and the
 * ISO 27001 page, which has a layout of its own.
 */
@Getter
public enum StandardField implements ConfigurableField {
	NOTE(Group.REQUIREMENT, "reason", "Note", null, null, null),
	// decides whether the requirement counts and shows its status
	SELECTED(Group.REQUIREMENT, "selected", "Tilvalgt/fravalgt", FieldLock.CALCULATION, null, null),
	UPDATED(Group.REQUIREMENT, "updatedAt", "Senest redigeret", null, null, null),
	// the responsible user may edit the requirement
	RESPONSIBLE_USER(Group.REQUIREMENT, "responsibleUser", "Ansvarlig", FieldLock.ACCESS, null, null),
	// the progress bar and the status filter are calculated from the status
	STATUS(Group.REQUIREMENT, "status", "Status", FieldLock.CALCULATION, null, null),
	DESCRIPTION(Group.REQUIREMENT, "description", "Efterlevelse af kravet", null, null, null),
	NSIS_PRACTICE(Group.REQUIREMENT, "nsisPractice", "Anmelders beskrivelse af opfyldelse (Praksis)", null, null, null),
	NSIS_SMART(Group.REQUIREMENT, "nsisSmart", "Anmelders beskrivelse af kontrolmål (SMART)", null, null, null),
	RELATIONS(Group.REQUIREMENT, "relations", "Relationer", null, null, null);

	/** The groups on the settings page. */
	private static final class Group {
		static final String REQUIREMENT = "Krav i understøttende standarder";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	StandardField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
