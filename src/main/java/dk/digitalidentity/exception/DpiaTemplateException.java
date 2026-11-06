package dk.digitalidentity.exception;

import lombok.Getter;

/**
 * The DPIA template cannot be changed the way it was asked for. The reason is a code, so the user interface and the API
 * can each tell it in their own words.
 */
@Getter
public class DpiaTemplateException extends RuntimeException {
	public enum Reason {
		CANNOT_OPT_OUT
	}

	private final Reason reason;

	public DpiaTemplateException(final Reason reason) {
		super(reason.name());
		this.reason = reason;
	}
}
