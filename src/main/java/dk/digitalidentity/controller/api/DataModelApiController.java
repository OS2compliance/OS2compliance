package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.service.ErDiagramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(value = "/api/v1/datamodel")
@Tag(name = "Data model resource")
@RequiredArgsConstructor
public class DataModelApiController {
	private final ErDiagramService erDiagramService;

	@Operation(summary = "Fetch the ER diagram", description = "Returns an ER diagram of the database in Mermaid erDiagram syntax. The diagram describes the database tables, the API resources use their own field names. Use 'entity' to get a single table with its neighbours.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The ER diagram", content = @Content(mediaType = "text/plain", schema = @Schema(type = "string"))),
			@ApiResponse(responseCode = "404", description = "Entity not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "er-diagram", produces = "text/plain;charset=UTF-8")
	public String erDiagram(@Parameter(description = "Table name (fx tasks) or entity name (fx Task) to centre the diagram on, omit for the whole model")
			@RequestParam(value = "entity", required = false) final String entity,
			@Parameter(description = "Number of relations to follow from the entity, values above 3 are treated as 3")
			@RequestParam(value = "depth", defaultValue = "1") final int depth,
			@Parameter(description = "Include columns in the diagram")
			@RequestParam(value = "columns", defaultValue = "true") final boolean columns) {
		return erDiagramService.renderMermaid(entity, depth, columns)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entity not found"));
	}
}
