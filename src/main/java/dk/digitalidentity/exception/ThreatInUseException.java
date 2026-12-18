package dk.digitalidentity.exception;

/**
 * A threat of a catalog has been answered in a risk assessment, so it cannot be deleted.
 */
public class ThreatInUseException extends RuntimeException {
	public ThreatInUseException(final String threatIdentifier) {
		super("The threat " + threatIdentifier + " has been answered in a risk assessment");
	}
}
