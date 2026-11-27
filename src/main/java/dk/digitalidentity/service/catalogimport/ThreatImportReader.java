package dk.digitalidentity.service.catalogimport;

import java.util.List;

public interface ThreatImportReader {

	/**
	 * Returns every row after the header row, untrimmed. Rows may be blank.
	 */
	List<ThreatImportRow> read(byte[] content);
}
