package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.IncidentApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.IncidentFieldEO;
import dk.digitalidentity.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/incident-fields")
@Tag(name = "Incident fields resource")
@RequiredArgsConstructor
public class IncidentFieldApiController {
	private final IncidentService incidentService;
	private final IncidentApiMapper incidentMapper;

	@Operation(summary = "List the incident questions", description = "Read only. The questions are set up in OS2compliance, and their IDs are used as fieldId when answering them on an incident. Ordered like the incident form.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All questions"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<IncidentFieldEO> list() {
		return incidentMapper.toFieldEOs(incidentService.getAllFields());
	}

	@Operation(summary = "Fetch an incident question")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a question"),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public IncidentFieldEO read(@PathVariable final Long id) {
		return incidentService.findField(id)
				.map(incidentMapper::toEO)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident field not found"));
	}
}
