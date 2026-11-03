package dk.digitalidentity.exception;

import lombok.Getter;

/**
 * The structure of a standard cannot be changed the way it was asked for. The reason is a code, so the user interface
 * and the API can each tell it in their own words.
 */
@Getter
public class StandardStructureException extends RuntimeException {
	public enum Reason {
		INVALID_NUMBER, DUPLICATE_NUMBER, IDENTIFIER_TAKEN, NO_FREE_IDENTIFIER, CONCURRENT_CREATION, INVALID_ORDER
	}

	private final Reason reason;
	private final String detail;

	public StandardStructureException(final Reason reason, final String detail) {
		super(reason + ": " + detail);
		this.reason = reason;
		this.detail = detail;
	}
}
