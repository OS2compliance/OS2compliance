package dk.digitalidentity.exception;

import lombok.Getter;

/**
 * A value of a choice list cannot be created, changed or deleted the way it was asked for. The reason is a code, so the
 * user interface and the API can each tell it in their own words.
 */
@Getter
public class ChoiceValueException extends RuntimeException {
	public enum Reason {
		LIST_NOT_CUSTOMIZABLE, VALUE_NOT_EDITABLE, DUPLICATE_IDENTIFIER, IN_USE
	}

	private final Reason reason;
	private final String detail;

	public ChoiceValueException(final Reason reason, final String detail) {
		super(reason + ": " + detail);
		this.reason = reason;
		this.detail = detail;
	}
}
