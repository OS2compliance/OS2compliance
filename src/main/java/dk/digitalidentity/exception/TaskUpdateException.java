package dk.digitalidentity.exception;

import lombok.Getter;

/**
 * A task cannot be created or updated the way it was asked for. The reason is a code, so the user interface and the API
 * can each tell it in their own words.
 */
@Getter
public class TaskUpdateException extends RuntimeException {
	public enum Reason {
		ALREADY_COMPLETED, START_DATE_AFTER_DEADLINE
	}

	private final Reason reason;

	public TaskUpdateException(final Reason reason) {
		super(reason.name());
		this.reason = reason;
	}
}
