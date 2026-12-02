package dk.digitalidentity.service.catalogimport;

import org.apache.commons.lang3.StringUtils;

public record ThreatImportRow(int rowNumber, String threatType, String description) {

	ThreatImportRow trimmed() {
		return new ThreatImportRow(rowNumber, StringUtils.trimToEmpty(threatType), StringUtils.trimToEmpty(description));
	}

	boolean isBlank() {
		return StringUtils.isAllBlank(threatType, description);
	}
}
