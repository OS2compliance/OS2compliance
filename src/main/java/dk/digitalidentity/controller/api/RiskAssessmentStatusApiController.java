package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.HiddenEO;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.service.ThreatAssessmentService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(value = "/api/v1/risk-assessments")
@Tag(name = "Risk assessment status resource")
@RequiredArgsConstructor
public class RiskAssessmentStatusApiController {
	private final ThreatAssessmentService threatAssessmentService;

	@Operation(summary = "Opt out of a risk assessment, or opt in again", description = "Sets whether the risk assessment is opted out. It can be sent again without changing anything, unlike the button in the user interface that flips the value.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}/hidden", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void setHidden(@PathVariable final Long id, @Valid @RequestBody final HiddenEO hiddenEO) {
		final ThreatAssessment assessment = threatAssessmentService.findById(id)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Risk assessment not found"));
		assessment.setHidden(hiddenEO.getHidden());
		threatAssessmentService.save(assessment);
	}
}
