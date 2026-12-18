package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.PrecautionApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PrecautionCreateEO;
import dk.digitalidentity.model.api.PrecautionEO;
import dk.digitalidentity.model.api.PrecautionUpdateEO;
import dk.digitalidentity.model.entity.Precaution;
import dk.digitalidentity.service.PrecautionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/precautions")
@Tag(name = "Precautions resource")
@RequiredArgsConstructor
public class PrecautionApiController {
	private final PrecautionService precautionService;
	private final PrecautionApiMapper precautionMapper;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch a precaution")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a precaution"),
			@ApiResponse(responseCode = "404", description = "Precaution not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public PrecautionEO read(@PathVariable final Long id) {
		return precautionMapper.toEO(findPrecaution(id));
	}

	@Operation(summary = "List all precautions", description = "The result is ordered by id")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All precautions"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<PrecautionEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		return precautionMapper.toEO(precautionService.getPaged(pageSize, page));
	}

	@Operation(summary = "Create a precaution", description = "The precaution is created on its own. Relating it to the threats of a risk assessment is a separate operation.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created precaution"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public PrecautionEO create(@Valid @RequestBody final PrecautionCreateEO precautionCreateEO) {
		final Precaution precaution = new Precaution();
		apply(precautionCreateEO, precaution);
		final Precaution saved = precautionService.save(precaution);
		entityManager.flush();
		entityManager.refresh(saved);
		return precautionMapper.toEO(saved);
	}

	@Operation(summary = "Update a precaution", description = "Updates a precaution, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Fields that are left out are cleared. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Precaution not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final PrecautionUpdateEO precautionUpdateEO) {
		final Precaution precaution = findPrecaution(id);
		if (precaution.getVersion() != precautionUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		apply(precautionUpdateEO, precaution);
		precautionService.save(precaution);
	}

	@Operation(summary = "Delete a precaution", description = "Deletes the precaution and its relations, so it is no longer related to any threats")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Precaution not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		precautionService.delete(findPrecaution(id));
	}

	private Precaution findPrecaution(final Long id) {
		return precautionService.get(id)
				// A deleted precaution is only marked as deleted, and loading by id does not filter on that
				.filter(precaution -> !precaution.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Precaution not found"));
	}

	private void apply(final PrecautionCreateEO eo, final Precaution precaution) {
		precaution.setName(eo.getName());
		precaution.setDescription(eo.getDescription());
		ApiProperties.replace(precaution, eo.getProperties(), Set.of());
	}
}
