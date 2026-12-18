package dk.digitalidentity.model.entity.interfaces;

import dk.digitalidentity.model.entity.enums.modules.FieldLock;

public interface ConfigurableField {
    String getKey();
	String getLabel();
	FieldLock getLock();
	String getGridColumnId();
	String getExcelField();

	/** Where the field is on the detail page, e.g. the tab. The settings page lists the fields grouped by it. */
	String getGroup();

	default boolean isLocked() {
		return getLock() != null;
	}
}
