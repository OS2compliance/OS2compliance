package dk.digitalidentity.service.catalogimport;

public class ThreatImportException extends RuntimeException {

	public ThreatImportException(final String message) {
		super(message);
	}

	public ThreatImportException(final String message, final Throwable cause) {
		super(message, cause);
	}
}
