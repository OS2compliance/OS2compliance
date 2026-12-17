package dk.digitalidentity.exception;

import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.service.AssetFieldOwnershipService.FieldOwner;
import lombok.Getter;

import java.util.Map;

/** An API client tried to change or maintain fields that another system maintains. */
@Getter
public class LockedFieldsException extends RuntimeException {
	private final transient Map<OwnableAssetField, FieldOwner> lockedFields;

	public LockedFieldsException(final Map<OwnableAssetField, FieldOwner> lockedFields) {
		super("Fields maintained by another system: " + lockedFields.keySet());
		this.lockedFields = lockedFields;
	}
}
