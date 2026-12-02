package dk.digitalidentity.controller.rest;

import dk.digitalidentity.exception.ThreatInUseException;
import dk.digitalidentity.mapping.ThreatMapper;
import dk.digitalidentity.model.ExcelColumn;
import dk.digitalidentity.model.ExcludeFromExport;
import dk.digitalidentity.model.dto.PageDTO;
import dk.digitalidentity.model.dto.ThreatCatalogThreatDTO;
import dk.digitalidentity.model.dto.excel.EntityListRequest;
import dk.digitalidentity.model.dto.excel.ExcelExportRequest;
import dk.digitalidentity.model.dto.excel.ExportMetadataDTO;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.model.entity.grid.ThreatCatalogGrid;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.ExcelExportHelperService;
import dk.digitalidentity.service.catalogimport.ThreatExcelWriter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequireConfiguration
@RequiredArgsConstructor
@RequestMapping(value = "rest/catalogs")
public class CatalogRestController {
    private final CatalogService catalogService;
    private final ThreatMapper threatMapper;
	private final ExcelExportHelperService excelExportHelperService;
	private final ThreatExcelWriter threatExcelWriter;
	private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	record CatalogGridDTO(String identifier, String name, int threatCount, boolean hidden, boolean inUse) {}

	@RequireReadOwnerOnly
    @PostMapping("list")
    public PageDTO<CatalogGridDTO> list(
            @RequestParam(value = "page", defaultValue = "0") final int page,
            @RequestParam(value = "limit", defaultValue = "50") final int limit,
            @RequestParam(value = "order", required = false) final String sortColumn,
            @RequestParam(value = "dir", defaultValue = "ASC") final String sortDirection,
            @RequestParam final Map<String, String> filters // Dynamic filters for search fields
    ) {
        final Page<ThreatCatalogGrid> catalogs = catalogService.getCatalogs(sortColumn, sortDirection, filters, page, limit);
        final List<CatalogGridDTO> content = catalogs.getContent().stream()
            .map(c -> new CatalogGridDTO(c.getIdentifier(), c.getName(), c.getThreatCount(), c.isHidden(), c.isInUse()))
            .collect(Collectors.toList());
        return new PageDTO<>(catalogs.getTotalElements(), content);
    }

	@RequireDeleteOwnerOnly
    @Transactional
    @DeleteMapping(value = "{catalogIdentifier}", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> delete(@PathVariable("catalogIdentifier") final String catalogIdentifier) {
        final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        catalogService.delete(catalog);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

	@RequireReadOwnerOnly
    @Transactional
    @GetMapping(value = "{catalogIdentifier}", produces = "application/json")
    public List<ThreatCatalogThreatDTO> list(@PathVariable("catalogIdentifier") final String catalogIdentifier) {
        final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return catalog.getThreats().stream()
            .map(t -> {
                final ThreatCatalogThreatDTO dto = threatMapper.toDTO(t);
                dto.setInUse(catalogService.threatInUse(t));
                return dto;
            })
            .collect(Collectors.toList());
    }

	@RequireReadOwnerOnly
	@Transactional
	@GetMapping("{catalogIdentifier}/export")
	public ResponseEntity<byte[]> exportThreats(@PathVariable("catalogIdentifier") final String catalogIdentifier) {
		final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final String name = StringUtils.defaultIfBlank(catalog.getName(), "trusselkatalog").replaceAll("[\\\\/:*?\"<>|]", "_");
		final String filename = name + " " + LocalDate.now() + ".xlsx";

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
				.contentType(XLSX)
				.body(threatExcelWriter.write(catalog.getThreats()));
	}

	@RequireDeleteOwnerOnly
    @Transactional
    @DeleteMapping(value = "{catalogIdentifier}/{identifier}", consumes = "application/json", produces = "application/json")
	public ResponseEntity<?> delete(@PathVariable("catalogIdentifier") final String catalogIdentifier,
			@PathVariable("identifier") final String identifier) {
		final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final ThreatCatalogThreat threat = catalogService.getThreat(catalog, identifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		try {
			catalogService.deleteThreat(catalog, threat);
		} catch (final ThreatInUseException e) {
			return new ResponseEntity<>(HttpStatus.CONFLICT);
		}
		return new ResponseEntity<>(HttpStatus.NO_CONTENT);
	}

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping(value = "{catalogIdentifier}/{identifier}/up", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> reorderUp(@PathVariable("catalogIdentifier") final String catalogIdentifier,
                                    @PathVariable("identifier") final String identifier) {
        reorder(catalogIdentifier, identifier, false);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping(value = "{catalogIdentifier}/{identifier}/down", consumes = "application/json", produces = "application/json")
    public ResponseEntity<?> reorderDown(@PathVariable("catalogIdentifier") final String catalogIdentifier,
                                                    @PathVariable("identifier") final String identifier) {
        reorder(catalogIdentifier, identifier, true);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

	private void reorder(final String catalogIdentifier, final String identifier, final boolean backwards) {
		final ThreatCatalog catalog = catalogService.get(catalogIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final ThreatCatalogThreat threat = catalogService.getThreat(catalog, identifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		catalogService.moveThreat(catalog, threat, backwards);
	}

	record CatalogExportDTO(
			@ExcludeFromExport
			String identifier,
			@ExcelColumn(headerName = "Katalog", order = 1)
			String name,
			@ExcelColumn(headerName = "Trusler", order = 2)
			int threatCount,
			@ExcelColumn(headerName = "Synlighed", order = 3)
			String visibility
	) {}

	@GetMapping("export-metadata")
	@RequireReadOwnerOnly
	public ExportMetadataDTO getExportMetadata() {
		return excelExportHelperService.getMetadata(CatalogExportDTO.class);
	}

	record CatalogEntityListItemDTO(String id, String name) {}

	@PostMapping("export-entities")
	@RequireReadOwnerOnly
	public List<CatalogEntityListItemDTO> getEntitiesForExport(@RequestBody final EntityListRequest request) {
		final Page<ThreatCatalogGrid> catalogs = catalogService.getCatalogs(
			request.getSortColumn(),
			request.getSortDirection() != null ? request.getSortDirection() : "ASC",
			request.getFilters() != null ? new HashMap<>(request.getFilters()) : new HashMap<>(),
			0,
			Integer.MAX_VALUE
		);
		return catalogs.getContent().stream()
			.map(c -> new CatalogEntityListItemDTO(c.getIdentifier(), c.getName()))
			.toList();
	}

	@PostMapping("export-custom")
	@RequireReadOwnerOnly
	public void exportCustom(
			@RequestBody ExcelExportRequest request,
			HttpServletResponse response
	) throws IOException {
		List<ThreatCatalog> catalogs = request.getSelectedIds().stream()
				.map(catalogService::get)
				.filter(opt -> opt.isPresent())
				.map(opt -> opt.get())
				.toList();

		if (catalogs.isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}

		List<CatalogExportDTO> dtos = catalogs.stream()
				.map(c -> new CatalogExportDTO(
						c.getIdentifier(),
						c.getName(),
						c.getThreats() != null ? c.getThreats().size() : 0,
						c.isHidden() ? "Skjult" : "Synlig"
				))
				.toList();

		excelExportHelperService.exportEntities(
				CatalogExportDTO.class,
				dtos,
				request,
				response
		);
	}

}
