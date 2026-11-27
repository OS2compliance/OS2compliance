package dk.digitalidentity.service.catalogimport;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class CsvThreatImportReader implements ThreatImportReader {
	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
			.setDelimiter(';')
			// Empty lines must count as records, so row numbers match the ones shown in Excel
			.setIgnoreEmptyLines(false)
			.build();

	@Override
	public List<ThreatImportRow> read(final byte[] content) {
		final String text = decodeUtf8(content);

		try (final CSVParser parser = FORMAT.parse(new StringReader(text))) {
			final List<ThreatImportRow> rows = new ArrayList<>();
			for (final CSVRecord record : parser) {
				if (record.getRecordNumber() > 1) {
					rows.add(new ThreatImportRow((int) record.getRecordNumber(), valueAt(record, 0), valueAt(record, 1)));
				}
			}
			return rows;
		} catch (final IOException | UncheckedIOException e) {
			throw new ThreatImportException("Filen kunne ikke læses som en CSV-fil", e);
		}
	}

	private static String decodeUtf8(final byte[] content) {
		try {
			final String text = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(content))
					.toString();
			// Excel adds a BOM when saving as "CSV UTF-8"
			return text.startsWith("\uFEFF") ? text.substring(1) : text;
		} catch (final CharacterCodingException e) {
			throw new ThreatImportException("Filen er ikke gemt som UTF-8. Gem den som »CSV UTF-8« i Excel og prøv igen.", e);
		}
	}

	private static String valueAt(final CSVRecord record, final int index) {
		return index < record.size() ? record.get(index) : "";
	}
}
