package dk.digitalidentity.service.catalogimport;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.row;
import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XlsxThreatImportReaderTest {
	private final XlsxThreatImportReader reader = new XlsxThreatImportReader();

	@Test
	void skipsHeaderAndUsesExcelRowNumbers() {
		final byte[] content = xlsx(List.of(
				row("Trusselstype", "Trussel"),
				row("Teknisk", "Første"),
				row("Organisatorisk", "Anden")
		));

		assertThat(reader.read(content)).containsExactly(
				new ThreatImportRow(2, "Teknisk", "Første"),
				new ThreatImportRow(3, "Organisatorisk", "Anden")
		);
	}

	@Test
	void readsDanishCharacters() {
		final byte[] content = xlsx(List.of(
				row("Trusselstype", "Trussel"),
				row("Åbenhed", "Æble, øl og åben dør")
		));

		assertThat(reader.read(content)).containsExactly(new ThreatImportRow(2, "Åbenhed", "Æble, øl og åben dør"));
	}

	@Test
	void readsNumbersAndMissingCellsAsText() throws IOException {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(); final ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			final Sheet sheet = workbook.createSheet("Trusler");
			sheet.createRow(0).createCell(0).setCellValue("Trusselstype");
			final Row row = sheet.createRow(1);
			row.createCell(0).setCellValue(42);
			workbook.write(out);

			assertThat(reader.read(out.toByteArray())).containsExactly(new ThreatImportRow(2, "42", ""));
		}
	}

	@Test
	void rejectsContentThatIsNotAnXlsxFile() {
		final byte[] content = "ikke en excel-fil".getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> reader.read(content))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filen kunne ikke læses som en Excel-fil (.xlsx)");
	}
}
