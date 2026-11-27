package dk.digitalidentity.controller.rest;

import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireReadAll;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.catalogimport.ThreatImportException;
import dk.digitalidentity.service.catalogimport.ThreatImportPreview;
import dk.digitalidentity.service.catalogimport.ThreatImportResult;
import dk.digitalidentity.service.catalogimport.ThreatImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequireConfiguration
@RequiredArgsConstructor
@RequestMapping("rest/catalogs/import")
public class CatalogImportRestController {
	private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	private final ThreatImportService threatImportService;
	private final CatalogService catalogService;

	record ImportErrorDTO(String message) {}

	@RequireReadAll
	@PostMapping("preview")
	public ThreatImportPreview preview(@RequestParam("file") final MultipartFile file) {
		return threatImportService.preview(file);
	}

	@RequireCreateAll
	@Transactional
	@PostMapping
	public ThreatImportResult importNew(
			@RequestParam("name") final String name,
			@RequestParam(value = "hidden", defaultValue = "true") final boolean hidden,
			@RequestParam("file") final MultipartFile file) {
		return threatImportService.importAsNewCatalog(name, hidden, file);
	}

	@RequireUpdateAll
	@Transactional
	@PostMapping("{catalogIdentifier}")
	public ThreatImportResult importInto(
			@PathVariable("catalogIdentifier") final String catalogIdentifier,
			@RequestParam("file") final MultipartFile file) {
		final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		return threatImportService.importIntoCatalog(catalog, file);
	}

	@RequireReadAll
	@GetMapping("template")
	public ResponseEntity<byte[]> template() {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("trusselkatalog-skabelon.xlsx").build().toString())
				.contentType(XLSX)
				.body(threatImportService.createTemplate());
	}

	@ExceptionHandler(ThreatImportException.class)
	public ResponseEntity<ImportErrorDTO> handleImportException(final ThreatImportException e) {
		return ResponseEntity.badRequest().body(new ImportErrorDTO(e.getMessage()));
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ImportErrorDTO> handleFileTooLarge() {
		return ResponseEntity.badRequest().body(new ImportErrorDTO("Filen er for stor (maks. 1 MB)"));
	}
}
