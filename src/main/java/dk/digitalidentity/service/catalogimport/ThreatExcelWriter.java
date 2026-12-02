package dk.digitalidentity.service.catalogimport;

import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import org.apache.commons.lang3.StringUtils;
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
import java.util.List;

@Component
public class ThreatExcelWriter {
	// Excel cannot hold more characters than this in a single cell
	private static final int MAX_CELL_LENGTH = 32_767;

	public byte[] writeTemplate() {
		return write(List.of());
	}

	public byte[] write(final List<ThreatCatalogThreat> threats) {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(); final ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			final Font font = workbook.createFont();
			font.setBold(true);
			final CellStyle headerStyle = workbook.createCellStyle();
			headerStyle.setFont(font);
			final CellStyle wrapStyle = workbook.createCellStyle();
			wrapStyle.setWrapText(true);

			final Sheet sheet = workbook.createSheet("Trusler");
			final Row header = sheet.createRow(0);
			createCell(header, 0, "Trusselstype", headerStyle);
			createCell(header, 1, "Trussel", headerStyle);

			int rowIndex = 1;
			for (final ThreatCatalogThreat threat : threats) {
				final Row row = sheet.createRow(rowIndex++);
				createCell(row, 0, StringUtils.truncate(threat.getThreatType(), MAX_CELL_LENGTH), null);
				createCell(row, 1, StringUtils.truncate(threat.getDescription(), MAX_CELL_LENGTH), wrapStyle);
			}

			sheet.setColumnWidth(0, 35 * 256);
			sheet.setColumnWidth(1, 100 * 256);

			workbook.write(out);
			return out.toByteArray();
		} catch (final IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void createCell(final Row row, final int column, final String text, final CellStyle style) {
		final Cell cell = row.createCell(column);
		cell.setCellValue(text);
		if (style != null) {
			cell.setCellStyle(style);
		}
	}
}
