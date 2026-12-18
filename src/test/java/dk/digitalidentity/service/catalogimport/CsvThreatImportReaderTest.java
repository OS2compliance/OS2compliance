package dk.digitalidentity.service.catalogimport;

import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.util.List;

import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.csv;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvThreatImportReaderTest {
	private final CsvThreatImportReader reader = new CsvThreatImportReader();

	@Test
	void readsSemicolonSeparatedUtf8() {
		final byte[] content = csv("Trusselstype;Trussel\nTeknisk;Æble, øl og åben dør\nOrganisatorisk;Anden\n");

		assertThat(reader.read(content)).containsExactly(
				new ThreatImportRow(2, "Teknisk", "Æble, øl og åben dør"),
				new ThreatImportRow(3, "Organisatorisk", "Anden")
		);
	}

	@Test
	void ignoresByteOrderMarkBeforeQuotedHeader() {
		final byte[] content = csv("\uFEFF\"Trusselstype\";\"Trussel\"\nTeknisk;Første\n");

		assertThat(reader.read(content)).containsExactly(new ThreatImportRow(2, "Teknisk", "Første"));
	}

	@Test
	void readsQuotedFieldsWithSemicolonsAndLineBreaks() {
		final byte[] content = csv("Trusselstype;Trussel\nTeknisk;\"Første; med semikolon\nog linjeskift\"\n");

		assertThat(reader.read(content)).containsExactly(
				new ThreatImportRow(2, "Teknisk", "Første; med semikolon\nog linjeskift")
		);
	}

	@Test
	void keepsExcelRowNumbersAcrossEmptyLines() {
		final byte[] content = csv("Trusselstype;Trussel\nA;Første\n\nB;Anden\n");

		final List<ThreatImportRow> rows = reader.read(content).stream()
				.filter(row -> !row.description().isEmpty())
				.toList();

		assertThat(rows).containsExactly(
				new ThreatImportRow(2, "A", "Første"),
				new ThreatImportRow(4, "B", "Anden")
		);
	}

	@Test
	void readsMissingColumnsAsEmpty() {
		final byte[] content = csv("Trusselstype;Trussel\nKun type\n");

		assertThat(reader.read(content)).containsExactly(new ThreatImportRow(2, "Kun type", ""));
	}

	@Test
	void rejectsFilesThatAreNotUtf8() {
		final byte[] content = "Trusselstype;Trussel\nTeknisk;Ændring\n".getBytes(Charset.forName("windows-1252"));

		assertThatThrownBy(() -> reader.read(content))
				.isInstanceOf(ThreatImportException.class)
				.hasMessageContaining("UTF-8");
	}
}
