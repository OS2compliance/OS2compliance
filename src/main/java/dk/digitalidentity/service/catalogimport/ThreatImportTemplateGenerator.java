package dk.digitalidentity.service.catalogimport;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

@Component
public class ThreatImportTemplateGenerator {

	public byte[] create() {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(); final ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			final Font font = workbook.createFont();
			font.setBold(true);
			final CellStyle headerStyle = workbook.createCellStyle();
			headerStyle.setFont(font);

			final Sheet sheet = workbook.createSheet("Trusler");
			final Row header = sheet.createRow(0);
			createHeaderCell(header, 0, "Trusselstype", headerStyle);
			createHeaderCell(header, 1, "Trussel", headerStyle);
			sheet.setColumnWidth(0, 35 * 256);
			sheet.setColumnWidth(1, 100 * 256);

			workbook.write(out);
			return out.toByteArray();
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void createHeaderCell(final Row header, final int column, final String text, final CellStyle style) {
		final Cell cell = header.createCell(column);
		cell.setCellValue(text);
		cell.setCellStyle(style);
	}
}
