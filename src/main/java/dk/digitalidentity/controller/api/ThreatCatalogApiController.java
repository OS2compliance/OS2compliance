package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.ThreatCatalogEO;
import dk.digitalidentity.model.api.ThreatCatalogThreatEO;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/threat-catalogs")
@Tag(name = "Threat catalogs resource")
@RequiredArgsConstructor
public class ThreatCatalogApiController {
	private final CatalogService catalogService;

	@Operation(summary = "List all threat catalogs", description = "Ordered by name. The threats are not included, fetch a single catalog to get them.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All threat catalogs"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<ThreatCatalogEO> list() {
		return catalogService.findAll().stream()
				.sorted(Comparator.comparing(ThreatCatalog::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)).thenComparing(ThreatCatalog::getIdentifier))
				.map(catalog -> toEO(catalog, false))
				.toList();
	}

	@Operation(summary = "Fetch a threat catalog with its threats")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a threat catalog"),
			@ApiResponse(responseCode = "404", description = "Threat catalog not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}", produces = "application/json")
	public ThreatCatalogEO read(@PathVariable final String identifier) {
		return toEO(findCatalog(identifier), true);
	}

	@Operation(summary = "Create a threat catalog", description = "Catalogs have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created threat catalog"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A catalog with the identifier already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public ThreatCatalogEO create(@Valid @RequestBody final ThreatCatalogEO catalogEO) {
		final String identifier = StringUtils.hasText(catalogEO.getIdentifier()) ? catalogEO.getIdentifier() : UUID.randomUUID().toString();
		// A deleted catalog is only marked as deleted and keeps its identifier
		if (catalogService.get(identifier).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A threat catalog with the identifier '" + identifier + "' already exists");
		}
		return toEO(catalogService.createCatalog(identifier, catalogEO.getName(), catalogEO.isHidden()), true);
	}

	@Operation(summary = "Update a threat catalog", description = "Replaces the name and whether the catalog is hidden. The identifier cannot be changed, so it is either left out or the same as before. The threats are changed through the threats of the catalog.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Threat catalog not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final String identifier, @Valid @RequestBody final ThreatCatalogEO catalogEO) {
		final ThreatCatalog catalog = findCatalog(identifier);
		requireSameIdentifier(catalogEO.getIdentifier(), catalog.getIdentifier());
		catalogService.updateCatalog(catalog, catalogEO.getName(), catalogEO.isHidden());
	}

	@Operation(summary = "Delete a threat catalog", description = "Deletes the catalog and its threats. A catalog that risk assessments use cannot be deleted, because removing it would take the answers with it.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Threat catalog not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The catalog is in use", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{identifier}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final String identifier) {
		final ThreatCatalog catalog = findCatalog(identifier);
		if (catalogService.inUse(catalog)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The threat catalog is used by risk assessments and cannot be deleted");
		}
		catalogService.delete(catalog);
	}

	@Operation(summary = "Fetch a threat of a catalog")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a threat"),
			@ApiResponse(responseCode = "404", description = "Threat catalog or threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}/threats/{threatIdentifier}", produces = "application/json")
	public ThreatCatalogThreatEO readThreat(@PathVariable final String identifier, @PathVariable final String threatIdentifier) {
		return toEO(findThreat(findCatalog(identifier), threatIdentifier));
	}

	@Operation(summary = "Create a threat in a catalog", description = "The threat is placed last among the threats of its type.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created threat"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Threat catalog not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A threat with the identifier already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{identifier}/threats", produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public ThreatCatalogThreatEO createThreat(@PathVariable final String identifier, @Valid @RequestBody final ThreatCatalogThreatEO threatEO) {
		final ThreatCatalog catalog = findCatalog(identifier);
		final String threatIdentifier = StringUtils.hasText(threatEO.getIdentifier()) ? threatEO.getIdentifier() : UUID.randomUUID().toString();
		if (catalogService.getThreat(threatIdentifier).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A threat with the identifier '" + threatIdentifier + "' already exists");
		}
		return toEO(catalogService.createThreat(catalog, threatIdentifier, threatEO.getThreatType(), threatEO.getDescription()));
	}

	@Operation(summary = "Update a threat of a catalog", description = "Replaces the type and the description. A threat that gets a new type is placed last among the threats of that type. The identifier cannot be changed, so it is either left out or the same as before.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Threat catalog or threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}/threats/{threatIdentifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateThreat(@PathVariable final String identifier, @PathVariable final String threatIdentifier, @Valid @RequestBody final ThreatCatalogThreatEO threatEO) {
		final ThreatCatalog catalog = findCatalog(identifier);
		final ThreatCatalogThreat threat = findThreat(catalog, threatIdentifier);
		requireSameIdentifier(threatEO.getIdentifier(), threat.getIdentifier());
		catalogService.updateThreat(catalog, threat, threatEO.getThreatType(), threatEO.getDescription());
	}

	@Operation(summary = "Delete a threat of a catalog", description = "A threat that has been answered in a risk assessment cannot be deleted, because the answer would lose its threat.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Threat catalog or threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The threat is in use", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{identifier}/threats/{threatIdentifier}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteThreat(@PathVariable final String identifier, @PathVariable final String threatIdentifier) {
		final ThreatCatalog catalog = findCatalog(identifier);
		final ThreatCatalogThreat threat = findThreat(catalog, threatIdentifier);
		// The user interface hides the button for a threat that has been answered, but the API has no button to hide
		if (catalogService.threatInUse(threat)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The threat has been answered in a risk assessment and cannot be deleted");
		}
		catalogService.deleteThreat(catalog, threat);
	}

	@Operation(summary = "Move a threat up", description = "Swaps places with the threat above it within the same type. Nothing happens if it is already first.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Threat catalog or threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{identifier}/threats/{threatIdentifier}/move-up")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveUp(@PathVariable final String identifier, @PathVariable final String threatIdentifier) {
		final ThreatCatalog catalog = findCatalog(identifier);
		catalogService.moveThreat(catalog, findThreat(catalog, threatIdentifier), false);
	}

	@Operation(summary = "Move a threat down", description = "Swaps places with the threat below it within the same type. Nothing happens if it is already last.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Threat catalog or threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{identifier}/threats/{threatIdentifier}/move-down")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveDown(@PathVariable final String identifier, @PathVariable final String threatIdentifier) {
		final ThreatCatalog catalog = findCatalog(identifier);
		catalogService.moveThreat(catalog, findThreat(catalog, threatIdentifier), true);
	}

	// A deleted catalog is only marked as deleted, so the lookup goes through the query that leaves those out
	private ThreatCatalog findCatalog(final String identifier) {
		return catalogService.findByIdentifierIn(Set.of(identifier)).stream()
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Threat catalog not found"));
	}

	private ThreatCatalogThreat findThreat(final ThreatCatalog catalog, final String threatIdentifier) {
		return catalogService.getThreat(catalog, threatIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Threat not found in the catalog"));
	}

	private static void requireSameIdentifier(final String requested, final String existing) {
		if (StringUtils.hasText(requested) && !requested.equals(existing)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The identifier cannot be changed");
		}
	}

	private ThreatCatalogEO toEO(final ThreatCatalog catalog, final boolean withThreats) {
		return ThreatCatalogEO.builder()
				.identifier(catalog.getIdentifier())
				.name(catalog.getName())
				.hidden(catalog.isHidden())
				.inUse(catalogService.inUse(catalog))
				.threats(withThreats && catalog.getThreats() != null
						? catalog.getThreats().stream().map(this::toEO).toList()
						: null)
				.build();
	}

	private ThreatCatalogThreatEO toEO(final ThreatCatalogThreat threat) {
		return ThreatCatalogThreatEO.builder()
				.identifier(threat.getIdentifier())
				.threatType(threat.getThreatType())
				.description(threat.getDescription())
				.sortKey(threat.getSortKey())
				.rights(threat.isRights())
				.inUse(catalogService.threatInUse(threat))
				.build();
	}
}
