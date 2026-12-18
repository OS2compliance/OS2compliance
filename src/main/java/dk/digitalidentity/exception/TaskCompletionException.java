package dk.digitalidentity.exception;

import lombok.Getter;

/**
 * A task or a control cannot be completed the way it was asked for. The reason is a code, so the user interface and the
 * API can each tell it in their own words.
 */
@Getter
public class TaskCompletionException extends RuntimeException {
	public enum Reason {
		ALREADY_COMPLETED, COMMENT_REQUIRED
	}

	private final Reason reason;

	public TaskCompletionException(final Reason reason) {
		super(reason.name());
		this.reason = reason;
	}
}
