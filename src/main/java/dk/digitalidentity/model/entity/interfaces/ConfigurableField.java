package dk.digitalidentity.model.entity.interfaces;

import dk.digitalidentity.model.entity.enums.modules.FieldLock;

public interface ConfigurableField {
    String getKey();
	String getLabel();
	FieldLock getLock();
	String getGridColumnId();
	String getExcelField();

	default boolean isLocked() {
		return getLock() != null;
	}
}
