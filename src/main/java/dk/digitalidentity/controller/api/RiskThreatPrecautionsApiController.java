package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.RiskThreatPrecautionsEO;
import dk.digitalidentity.model.entity.Precaution;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import dk.digitalidentity.service.PrecautionService;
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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/risk-assessments/{id}/threats/precautions")
@Tag(name = "Risk assessment threat precautions resource")
@RequiredArgsConstructor
public class RiskThreatPrecautionsApiController {
	private final ThreatAssessmentService threatAssessmentService;
	private final PrecautionService precautionService;

	@Operation(summary = "Set the precautions of a threat", description = "Replaces the precautions of the threat, like in the user interface, so precautions that are left out are removed from it. The precautions that are set are also related to the assets of the risk assessment, and the assets never lose a precaution because of this. The answer to the threat is created if it does not exist yet. The precautions of the threats are shown by /risk-assessments/{id}/threats.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found, or the risk assessment is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final RiskThreatPrecautionsEO precautionsEO) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final boolean catalogThreat = precautionsEO.getCatalogThreatIdentifier() != null;
		if (catalogThreat == (precautionsEO.getCustomThreatId() != null)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A threat is identified by either catalogThreatIdentifier or customThreatId");
		}
		if (precautionsEO.getPrecautionIds().contains(null)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A precaution ID cannot be empty");
		}
		final Set<Long> wantedIds = new LinkedHashSet<>(precautionsEO.getPrecautionIds());
		final List<Precaution> precautions = wantedIds.stream().map(this::findPrecaution).toList();

		final ThreatAssessmentResponse response = catalogThreat
				? threatAssessmentService.findOrCreateCatalogResponse(assessment, precautionsEO.getCatalogThreatIdentifier())
				: threatAssessmentService.findOrCreateCustomResponse(assessment, precautionsEO.getCustomThreatId());
		threatAssessmentService.setPrecautions(assessment, response, precautions);
	}

	private ThreatAssessment findInternalAssessment(final Long id) {
		final ThreatAssessment assessment = threatAssessmentService.findById(id)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Risk assessment not found"));
		if (assessment.isFromExternalSource()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "An external risk assessment has no threats");
		}
		return assessment;
	}

	private Precaution findPrecaution(final Long precautionId) {
		return precautionService.get(precautionId)
				.filter(precaution -> !precaution.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Precaution " + precautionId + " not found"));
	}
}
