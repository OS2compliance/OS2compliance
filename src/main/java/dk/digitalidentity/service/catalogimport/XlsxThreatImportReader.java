package dk.digitalidentity.service.catalogimport;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class XlsxThreatImportReader implements ThreatImportReader {

	@Override
	public List<ThreatImportRow> read(final byte[] content) {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
			final Sheet sheet = workbook.getSheetAt(0);
			final FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
			// DataFormatter is not thread-safe, so it cannot be shared by this singleton
			final DataFormatter formatter = new DataFormatter();
			final List<ThreatImportRow> rows = new ArrayList<>();

			for (final Row row : sheet) {
				if (row.getRowNum() == sheet.getFirstRowNum()) {
					continue;
				}
				rows.add(new ThreatImportRow(
						row.getRowNum() + 1,
						formatter.formatCellValue(row.getCell(0), evaluator),
						formatter.formatCellValue(row.getCell(1), evaluator)
				));
			}
			return rows;
		} catch (final IOException | RuntimeException e) {
			throw new ThreatImportException("Filen kunne ikke læses som en Excel-fil (.xlsx)", e);
		}
	}
}
