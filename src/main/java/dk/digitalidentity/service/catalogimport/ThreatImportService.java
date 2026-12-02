package dk.digitalidentity.service.catalogimport;

import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ThreatImportService {
	static final int MAX_ROWS = 1000;
	static final int MAX_TYPE_LENGTH = 255;
	// The description column is TEXT, which is limited in bytes and not in characters
	static final int MAX_DESCRIPTION_BYTES = 65_535;
	static final int MAX_REPORTED_ERRORS = 100;

	private final CatalogService catalogService;
	private final XlsxThreatImportReader xlsxReader;
	private final CsvThreatImportReader csvReader;
	private final ThreatExcelWriter excelWriter;

	private record ParsedImport(List<ThreatImportRow> rows, List<ThreatImportRowError> errors) {
	}

	public ThreatImportPreview preview(final MultipartFile file) {
		final ParsedImport parsed = parse(file);
		return new ThreatImportPreview(
				parsed.rows().size(),
				countByType(parsed.rows()),
				parsed.errors().stream().limit(MAX_REPORTED_ERRORS).toList(),
				parsed.errors().size()
		);
	}

	@Transactional
	public ThreatImportResult importAsNewCatalog(final String name, final boolean hidden, final MultipartFile file) {
		if (StringUtils.isBlank(name)) {
			throw new ThreatImportException("Navn mangler");
		}
		final List<ThreatImportRow> rows = validRows(file);
		final ThreatCatalog catalog = catalogService.createCatalog(null, name.trim(), hidden);
		addThreats(catalog, rows);
		return new ThreatImportResult(catalog.getIdentifier(), rows.size());
	}

	@Transactional
	public ThreatImportResult importIntoCatalog(final ThreatCatalog catalog, final MultipartFile file) {
		final List<ThreatImportRow> rows = validRows(file);
		addThreats(catalog, rows);
		return new ThreatImportResult(catalog.getIdentifier(), rows.size());
	}

	public byte[] createTemplate() {
		return excelWriter.writeTemplate();
	}

	private List<ThreatImportRow> validRows(final MultipartFile file) {
		final List<ThreatImportRow> rows = parse(file).rows();
		if (rows.isEmpty()) {
			throw new ThreatImportException("Filen indeholder ingen gyldige trusler");
		}
		return rows;
	}

	private void addThreats(final ThreatCatalog catalog, final List<ThreatImportRow> rows) {
		rows.forEach(row -> catalogService.createThreat(catalog, null, row.threatType(), row.description()));
	}

	private ParsedImport parse(final MultipartFile file) {
		if (file.isEmpty()) {
			throw new ThreatImportException("Filen er tom");
		}

		final List<ThreatImportRow> rawRows = readerFor(file.getOriginalFilename()).read(readContent(file));
		final List<ThreatImportRow> rows = new ArrayList<>();
		final List<ThreatImportRowError> errors = new ArrayList<>();

		for (final ThreatImportRow rawRow : rawRows) {
			if (rawRow.isBlank()) {
				continue;
			}
			if (rows.size() + errors.size() >= MAX_ROWS) {
				throw new ThreatImportException("Filen indeholder mere end " + MAX_ROWS + " rækker");
			}

			final ThreatImportRow row = rawRow.trimmed();
			final Optional<String> problem = validate(row);
			if (problem.isPresent()) {
				errors.add(new ThreatImportRowError(row.rowNumber(), problem.get()));
			} else {
				rows.add(row);
			}
		}

		if (rows.isEmpty() && errors.isEmpty()) {
			throw new ThreatImportException("Filen indeholder ingen trusler");
		}
		return new ParsedImport(rows, errors);
	}

	private ThreatImportReader readerFor(final String filename) {
		final String lowerCaseName = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
		if (lowerCaseName.endsWith(".xlsx")) {
			return xlsxReader;
		}
		if (lowerCaseName.endsWith(".csv")) {
			return csvReader;
		}
		throw new ThreatImportException("Filtypen understøttes ikke. Vælg en .xlsx- eller .csv-fil");
	}

	private static byte[] readContent(final MultipartFile file) {
		try {
			return file.getBytes();
		} catch (final IOException e) {
			throw new ThreatImportException("Filen kunne ikke læses", e);
		}
	}

	private static Optional<String> validate(final ThreatImportRow row) {
		if (row.threatType().isEmpty()) {
			return Optional.of("Trusselstype mangler");
		}
		if (row.description().isEmpty()) {
			return Optional.of("Trussel mangler");
		}
		if (row.threatType().length() > MAX_TYPE_LENGTH) {
			return Optional.of("Trusselstypen er for lang (maks. " + MAX_TYPE_LENGTH + " tegn)");
		}
		if (row.description().getBytes(StandardCharsets.UTF_8).length > MAX_DESCRIPTION_BYTES) {
			return Optional.of("Truslen er for lang");
		}
		return Optional.empty();
	}

	private static List<ThreatImportPreview.TypeCount> countByType(final List<ThreatImportRow> rows) {
		// Grouped case-insensitively like CatalogService does, so "teknisk" and "Teknisk" are one type
		return rows.stream()
				.collect(Collectors.groupingBy(row -> row.threatType().toLowerCase(Locale.ROOT), LinkedHashMap::new, Collectors.toList()))
				.values().stream()
				.map(group -> new ThreatImportPreview.TypeCount(group.get(0).threatType(), group.size()))
				.toList();
	}
}
