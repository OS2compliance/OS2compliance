package dk.digitalidentity.exception;

import dk.digitalidentity.model.entity.enums.ThreatDatabaseType;
import lombok.Getter;

/**
 * A threat that a client asked for is not part of the risk assessment, either because its catalog is not selected or
 * because it is not one of the custom threats of the risk assessment.
 */
@Getter
public class ThreatNotFoundException extends RuntimeException {
	private final ThreatDatabaseType type;
	private final String threat;

	public ThreatNotFoundException(final ThreatDatabaseType type, final String threat) {
		super(type + " threat " + threat + " not found in the risk assessment");
		this.type = type;
		this.threat = threat;
	}
}
