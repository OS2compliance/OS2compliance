package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.ThreatAssessmentResponseDao;
import dk.digitalidentity.event.ThreatAssessmentUpdatedEvent;
import dk.digitalidentity.model.api.CustomThreatEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.CustomThreat;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.ThreatAssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/risk-assessments/{id}/custom-threats")
@Tag(name = "Risk assessment custom threats resource")
@RequiredArgsConstructor
public class RiskCustomThreatsApiController {
	private final ThreatAssessmentService threatAssessmentService;
	private final ThreatAssessmentResponseDao threatAssessmentResponseDao;
	private final RelationService relationService;
	private final ApplicationEventPublisher eventPublisher;
	private final EntityManager entityManager;

	@Operation(summary = "Create a custom threat", description = "Adds a threat to this risk assessment only. The threats of a risk assessment, with their answers, are fetched and answered through /risk-assessments/{id}/threats.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created custom threat"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found, or the risk assessment is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public CustomThreatEO create(@PathVariable final Long id, @Valid @RequestBody final CustomThreatEO customThreatEO) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final CustomThreat threat = new CustomThreat();
		threat.setThreatType(customThreatEO.getThreatType());
		threat.setDescription(customThreatEO.getDescription());
		threat.setThreatAssessment(assessment);
		assessment.getCustomThreats().add(threat);
		// The assessment is already managed, so flushing saves the new threat itself and gives it its ID.
		// Saving the assessment would make a copy of the threat and leave this one without an ID
		entityManager.flush();
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(id).build());
		return toEO(threat);
	}

	@Operation(summary = "Update a custom threat")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment or custom threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{threatId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @PathVariable final Long threatId, @Valid @RequestBody final CustomThreatEO customThreatEO) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final CustomThreat threat = findThreat(assessment, threatId);
		threat.setThreatType(customThreatEO.getThreatType());
		threat.setDescription(customThreatEO.getDescription());
		threatAssessmentService.save(assessment);
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(id).build());
	}

	@Operation(summary = "Delete a custom threat", description = "Deletes the threat, the answer to it and its relations. The overall assessment is calculated again.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Risk assessment or custom threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{threatId}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id, @PathVariable final Long threatId) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final CustomThreat threat = findThreat(assessment, threatId);
		final List<ThreatAssessmentResponse> responses = assessment.getThreatAssessmentResponses().stream()
				.filter(response -> response.getCustomThreat() != null && response.getCustomThreat().getId().equals(threatId))
				.toList();
		for (final ThreatAssessmentResponse response : responses) {
			relationService.deleteRelatedTo(response.getId());
			assessment.getThreatAssessmentResponses().remove(response);
			threatAssessmentResponseDao.delete(response);
		}
		// The answers refer to the custom threat, so they have to be gone before it is
		entityManager.flush();
		assessment.getCustomThreats().remove(threat);
		threatAssessmentService.save(assessment);
		threatAssessmentService.setThreatAssessmentColor(assessment);
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(id).build());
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

	private CustomThreat findThreat(final ThreatAssessment assessment, final Long threatId) {
		return assessment.getCustomThreats().stream()
				.filter(threat -> threat.getId().equals(threatId))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Custom threat not found"));
	}

	private static CustomThreatEO toEO(final CustomThreat threat) {
		return CustomThreatEO.builder().id(threat.getId()).threatType(threat.getThreatType()).description(threat.getDescription()).build();
	}
}
