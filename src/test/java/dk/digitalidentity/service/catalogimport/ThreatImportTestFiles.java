package dk.digitalidentity.service.catalogimport;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class ThreatImportTestFiles {

	private ThreatImportTestFiles() {
	}

	static String[] row(final String... values) {
		return values;
	}

	static byte[] xlsx(final List<String[]> rows) {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(); final ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			final Sheet sheet = workbook.createSheet("Trusler");
			for (int i = 0; i < rows.size(); i++) {
				final Row row = sheet.createRow(i);
				final String[] values = rows.get(i);
				for (int j = 0; j < values.length; j++) {
					row.createCell(j).setCellValue(values[j]);
				}
			}
			workbook.write(out);
			return out.toByteArray();
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static byte[] csv(final String content) {
		return content.getBytes(StandardCharsets.UTF_8);
	}

	static MultipartFile file(final String filename, final byte[] content) {
		return new MockMultipartFile("file", filename, "application/octet-stream", content);
	}
}
