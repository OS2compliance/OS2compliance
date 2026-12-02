package dk.digitalidentity.service.catalogimport;

import java.util.List;

/**
 * The list of errors is capped, errorCount is the total number of rows that could not be read.
 */
public record ThreatImportPreview(int threatCount, List<TypeCount> types, List<ThreatImportRowError> errors, int errorCount) {

	public record TypeCount(String threatType, int count) {
	}
}
