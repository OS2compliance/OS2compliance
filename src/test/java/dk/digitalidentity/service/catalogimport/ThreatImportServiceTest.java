package dk.digitalidentity.service.catalogimport;

import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.service.CatalogService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.csv;
import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.file;
import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.row;
import static dk.digitalidentity.service.catalogimport.ThreatImportTestFiles.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ThreatImportServiceTest {
	private static final String[] HEADER = row("Trusselstype", "Trussel");

	@Mock
	private CatalogService catalogService;

	private ThreatImportService service;

	@BeforeEach
	void setUp() {
		service = new ThreatImportService(catalogService, new XlsxThreatImportReader(), new CsvThreatImportReader(), new ThreatExcelWriter());
	}

	@Test
	void previewCountsThreatsPerTypeInFileOrder() {
		final ThreatImportPreview preview = service.preview(file("trusler.xlsx", xlsx(threats(80))));

		assertThat(preview.threatCount()).isEqualTo(80);
		assertThat(preview.errors()).isEmpty();
		assertThat(preview.types())
				.extracting(ThreatImportPreview.TypeCount::threatType, ThreatImportPreview.TypeCount::count)
				.containsExactly(
						tuple("Fysisk sikkerhed", 14),
						tuple("Adgangsstyring", 14),
						tuple("Menneskelige fejl", 13),
						tuple("Ondsindet kode", 13),
						tuple("Leverandører", 13),
						tuple("Ændringer og åbenhed", 13)
				);
	}

	@Test
	void previewGroupsTypesCaseInsensitivelyUnderFirstSpelling() {
		final byte[] content = xlsx(List.of(
				HEADER,
				row("Teknisk", "Første"),
				row("teknisk", "Anden"),
				row("TEKNISK", "Tredje"),
				row("Organisatorisk", "Fjerde")
		));

		final ThreatImportPreview preview = service.preview(file("trusler.xlsx", content));

		assertThat(preview.types())
				.extracting(ThreatImportPreview.TypeCount::threatType, ThreatImportPreview.TypeCount::count)
				.containsExactly(tuple("Teknisk", 3), tuple("Organisatorisk", 1));
	}

	@Test
	void previewListsRowsThatCannotBeRead() {
		final byte[] content = xlsx(List.of(
				HEADER,
				row("Teknisk", "Gyldig"),
				row("", "Mangler type"),
				row("Teknisk", ""),
				row("x".repeat(256), "For lang type"),
				row("", ""),
				row("Teknisk", "Også gyldig")
		));

		final ThreatImportPreview preview = service.preview(file("trusler.xlsx", content));

		assertThat(preview.threatCount()).isEqualTo(2);
		assertThat(preview.errorCount()).isEqualTo(3);
		assertThat(preview.errors()).containsExactly(
				new ThreatImportRowError(3, "Trusselstype mangler"),
				new ThreatImportRowError(4, "Trussel mangler"),
				new ThreatImportRowError(5, "Trusselstypen er for lang (maks. 255 tegn)")
		);
	}

	@Test
	void previewReportsDescriptionsAboveTheColumnLimit() {
		final String content = "Trusselstype;Trussel\nTeknisk;" + "y".repeat(65_536) + "\nTeknisk;Gyldig\n";

		final ThreatImportPreview preview = service.preview(file("trusler.csv", csv(content)));

		assertThat(preview.threatCount()).isEqualTo(1);
		assertThat(preview.errors()).containsExactly(new ThreatImportRowError(2, "Truslen er for lang"));
	}

	@Test
	void previewCapsTheNumberOfReportedErrors() {
		final List<String[]> rows = new ArrayList<>();
		rows.add(HEADER);
		for (int i = 0; i < 150; i++) {
			rows.add(row("Teknisk", ""));
		}
		rows.add(row("Teknisk", "Gyldig"));

		final ThreatImportPreview preview = service.preview(file("trusler.xlsx", xlsx(rows)));

		assertThat(preview.errors()).hasSize(ThreatImportService.MAX_REPORTED_ERRORS);
		assertThat(preview.errorCount()).isEqualTo(150);
		assertThat(preview.threatCount()).isEqualTo(1);
	}

	@Test
	void previewGivesSameResultForCsvAndXlsx() {
		final byte[] xlsxContent = xlsx(List.of(
				HEADER,
				row("Teknisk", "Æble og øl"),
				row("Organisatorisk", "Åben dør"),
				row("", "Mangler type")
		));
		final byte[] csvContent = csv("Trusselstype;Trussel\nTeknisk;Æble og øl\nOrganisatorisk;Åben dør\n;Mangler type\n");

		assertThat(service.preview(file("trusler.csv", csvContent)))
				.isEqualTo(service.preview(file("trusler.xlsx", xlsxContent)));
	}

	@Test
	void previewRejectsUnsupportedFileType() {
		final MultipartFile pdf = file("trusler.pdf", new byte[] {1, 2, 3});

		assertThatThrownBy(() -> service.preview(pdf))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filtypen understøttes ikke. Vælg en .xlsx- eller .csv-fil");
	}

	@Test
	void previewRejectsEmptyFile() {
		final MultipartFile empty = file("trusler.xlsx", new byte[0]);

		assertThatThrownBy(() -> service.preview(empty))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filen er tom");
	}

	@Test
	void previewRejectsFileWithOnlyHeader() {
		final MultipartFile onlyHeader = file("trusler.xlsx", xlsx(List.<String[]>of(HEADER)));

		assertThatThrownBy(() -> service.preview(onlyHeader))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filen indeholder ingen trusler");
	}

	@Test
	void previewAcceptsMaxRowsButRejectsMore() {
		final ThreatImportPreview preview = service.preview(file("trusler.xlsx", xlsx(threats(ThreatImportService.MAX_ROWS))));
		assertThat(preview.threatCount()).isEqualTo(ThreatImportService.MAX_ROWS);

		final MultipartFile tooMany = file("trusler.xlsx", xlsx(threats(ThreatImportService.MAX_ROWS + 1)));
		assertThatThrownBy(() -> service.preview(tooMany))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filen indeholder mere end 1000 rækker");
	}

	@Test
	void importAsNewCatalogCreatesThreatsInFileOrder() {
		final ThreatCatalog catalog = catalog("catalog-1");
		when(catalogService.createCatalog(null, "Norddjurs", true)).thenReturn(catalog);
		final MultipartFile file = file("trusler.xlsx", xlsx(List.of(
				HEADER,
				row("Teknisk", "Første"),
				row("Organisatorisk", "Anden"),
				row("Teknisk", "Tredje")
		)));

		final ThreatImportResult result = service.importAsNewCatalog("  Norddjurs ", true, file);

		assertThat(result).isEqualTo(new ThreatImportResult("catalog-1", 3));
		final InOrder inOrder = inOrder(catalogService);
		inOrder.verify(catalogService).createCatalog(null, "Norddjurs", true);
		inOrder.verify(catalogService).createThreat(catalog, null, "Teknisk", "Første");
		inOrder.verify(catalogService).createThreat(catalog, null, "Organisatorisk", "Anden");
		inOrder.verify(catalogService).createThreat(catalog, null, "Teknisk", "Tredje");
	}

	@Test
	void importSkipsRowsThatCannotBeRead() {
		final ThreatCatalog catalog = catalog("catalog-1");
		when(catalogService.createCatalog(null, "Norddjurs", false)).thenReturn(catalog);
		final MultipartFile file = file("trusler.xlsx", xlsx(List.of(
				HEADER,
				row("Teknisk", "Gyldig"),
				row("", "Mangler type"),
				row("Teknisk", "Også gyldig")
		)));

		final ThreatImportResult result = service.importAsNewCatalog("Norddjurs", false, file);

		assertThat(result.importedCount()).isEqualTo(2);
		verify(catalogService, times(2)).createThreat(eq(catalog), isNull(), anyString(), anyString());
	}

	@Test
	void importRejectsFileWithoutValidThreats() {
		final MultipartFile file = file("trusler.xlsx", xlsx(List.of(HEADER, row("", "Mangler type"))));

		assertThatThrownBy(() -> service.importAsNewCatalog("Norddjurs", true, file))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Filen indeholder ingen gyldige trusler");
		verifyNoInteractions(catalogService);
	}

	@Test
	void importAsNewCatalogRequiresName() {
		final MultipartFile file = file("trusler.xlsx", xlsx(threats(1)));

		assertThatThrownBy(() -> service.importAsNewCatalog("  ", true, file))
				.isInstanceOf(ThreatImportException.class)
				.hasMessage("Navn mangler");
		verifyNoInteractions(catalogService);
	}

	@Test
	void importIntoCatalogAddsThreatsToExistingCatalog() {
		final ThreatCatalog catalog = catalog("catalog-2");
		final MultipartFile file = file("trusler.csv", csv("Trusselstype;Trussel\nTeknisk;Første\nOrganisatorisk;Anden\n"));

		final ThreatImportResult result = service.importIntoCatalog(catalog, file);

		assertThat(result).isEqualTo(new ThreatImportResult("catalog-2", 2));
		verify(catalogService).createThreat(catalog, null, "Teknisk", "Første");
		verify(catalogService).createThreat(catalog, null, "Organisatorisk", "Anden");
	}

	@Test
	void templateHasHeaderRowWithTheTwoColumns() throws IOException {
		try (final XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(service.createTemplate()))) {
			final Row header = workbook.getSheetAt(0).getRow(0);

			assertThat(header.getCell(0).getStringCellValue()).isEqualTo("Trusselstype");
			assertThat(header.getCell(1).getStringCellValue()).isEqualTo("Trussel");
		}
	}

	private static ThreatCatalog catalog(final String identifier) {
		final ThreatCatalog catalog = new ThreatCatalog();
		catalog.setIdentifier(identifier);
		return catalog;
	}

	private static List<String[]> threats(final int count) {
		final String[] types = {"Fysisk sikkerhed", "Adgangsstyring", "Menneskelige fejl", "Ondsindet kode", "Leverandører", "Ændringer og åbenhed"};
		final List<String[]> rows = new ArrayList<>();
		rows.add(HEADER);
		for (int i = 0; i < count; i++) {
			rows.add(row(types[i % types.length], "Trussel nr. " + (i + 1) + " med æ, ø og å"));
		}
		return rows;
	}
}
