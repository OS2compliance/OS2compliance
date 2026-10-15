package dk.digitalidentity.controller.api;

import dk.digitalidentity.event.ThreatAssessmentUpdatedEvent;
import dk.digitalidentity.mapping.RiskThreatApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.RiskThreatEO;
import dk.digitalidentity.model.api.RiskThreatsEO;
import dk.digitalidentity.model.entity.CustomThreat;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.ThreatMethod;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.ScaleService;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/risk-assessments/{id}/threats")
@Tag(name = "Risk assessment threats resource")
@RequiredArgsConstructor
public class RiskThreatsApiController {
	private final ThreatAssessmentService threatAssessmentService;
	private final RiskThreatApiMapper threatMapper;
	private final RelationService relationService;
	private final ScaleService scaleService;
	private final ApplicationEventPublisher eventPublisher;

	@Operation(summary = "Fetch the threats of a risk assessment", description = "The threats of the selected catalogs followed by the custom threats, each with the answer that has been given to it. External risk assessments have no threats.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The threats"),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found, or the risk assessment is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public RiskThreatsEO read(@PathVariable final Long id) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final Map<String, ThreatAssessmentResponse> catalogResponses = new HashMap<>();
		final Map<Long, ThreatAssessmentResponse> customResponses = new HashMap<>();
		for (final ThreatAssessmentResponse response : assessment.getThreatAssessmentResponses()) {
			if (response.getThreatCatalogThreat() != null) {
				catalogResponses.put(response.getThreatCatalogThreat().getIdentifier(), response);
			} else if (response.getCustomThreat() != null) {
				customResponses.put(response.getCustomThreat().getId(), response);
			}
		}

		final List<RiskThreatEO> threats = new ArrayList<>();
		assessment.getThreatCatalogs().stream()
				.flatMap(catalog -> catalog.getThreats().stream())
				.forEach(threat -> threats.add(toEO(threat, catalogResponses.get(threat.getIdentifier()))));
		assessment.getCustomThreats()
				.forEach(threat -> threats.add(toEO(threat, customResponses.get(threat.getId()))));
		return RiskThreatsEO.builder().threats(threats).build();
	}

	@Operation(summary = "Update the threats of a risk assessment", description = "Only the threats that are sent are changed, the others are left as they are. The answer to a threat that is sent is replaced, so values that are left out are cleared. A threat that is not relevant has no probability and no consequences, and a method of NONE or ACCEPT has no residual risk, like in the user interface. The overall assessment is calculated afterwards.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found, or the risk assessment is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final RiskThreatsEO riskThreatsEO) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		final Set<Integer> scale = scaleService.getConsequenceScale().keySet();
		final Set<String> seen = new HashSet<>();
		for (final RiskThreatEO eo : riskThreatsEO.getThreats() == null ? List.<RiskThreatEO>of() : riskThreatsEO.getThreats()) {
			final boolean catalogThreat = eo.getCatalogThreatIdentifier() != null;
			if (catalogThreat == (eo.getCustomThreatId() != null)) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A threat is identified by either catalogThreatIdentifier or customThreatId");
			}
			if (!seen.add(catalogThreat ? "catalog:" + eo.getCatalogThreatIdentifier() : "custom:" + eo.getCustomThreatId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A threat is sent more than once");
			}
			validateValues(eo, assessment, scale);
			final ThreatAssessmentResponse response = catalogThreat
					? findOrCreateResponse(assessment, findCatalogThreat(assessment, eo.getCatalogThreatIdentifier()), null)
					: findOrCreateResponse(assessment, null, findCustomThreat(assessment, eo.getCustomThreatId()));
			apply(eo, response);
		}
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

	private ThreatCatalogThreat findCatalogThreat(final ThreatAssessment assessment, final String identifier) {
		return assessment.getThreatCatalogs().stream()
				.flatMap(catalog -> catalog.getThreats().stream())
				.filter(threat -> threat.getIdentifier().equals(identifier))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Threat " + identifier + " does not belong to a selected catalog"));
	}

	private CustomThreat findCustomThreat(final ThreatAssessment assessment, final Long threatId) {
		return assessment.getCustomThreats().stream()
				.filter(threat -> threat.getId().equals(threatId))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Custom threat " + threatId + " does not exist"));
	}

	// The user interface creates the answer the first time a value is set
	private ThreatAssessmentResponse findOrCreateResponse(final ThreatAssessment assessment, final ThreatCatalogThreat catalogThreat, final CustomThreat customThreat) {
		return assessment.getThreatAssessmentResponses().stream()
				.filter(response -> catalogThreat != null
						? response.getThreatCatalogThreat() != null && response.getThreatCatalogThreat().getIdentifier().equals(catalogThreat.getIdentifier())
						: response.getCustomThreat() != null && response.getCustomThreat().getId().equals(customThreat.getId()))
				.findAny()
				.orElseGet(() -> threatAssessmentService.createResponse(assessment, catalogThreat, customThreat));
	}

	private static void apply(final RiskThreatEO eo, final ThreatAssessmentResponse response) {
		response.setNotRelevant(eo.isNotRelevant());
		if (eo.isNotRelevant()) {
			response.setProbability(null);
			response.setConfidentialityRegistered(null);
			response.setIntegrityRegistered(null);
			response.setAvailabilityRegistered(null);
			response.setConfidentialityOrganisation(null);
			response.setIntegrityOrganisation(null);
			response.setAvailabilityOrganisation(null);
			response.setConfidentialitySociety(null);
			response.setIntegritySociety(null);
			response.setAvailabilitySociety(null);
			response.setAuthenticitySociety(null);
		} else {
			response.setProbability(eo.getProbability());
			response.setConfidentialityRegistered(eo.getConfidentialityRegistered());
			response.setIntegrityRegistered(eo.getIntegrityRegistered());
			response.setAvailabilityRegistered(eo.getAvailabilityRegistered());
			response.setConfidentialityOrganisation(eo.getConfidentialityOrganisation());
			response.setIntegrityOrganisation(eo.getIntegrityOrganisation());
			response.setAvailabilityOrganisation(eo.getAvailabilityOrganisation());
			response.setConfidentialitySociety(eo.getConfidentialitySociety());
			response.setIntegritySociety(eo.getIntegritySociety());
			response.setAvailabilitySociety(eo.getAvailabilitySociety());
			response.setAuthenticitySociety(eo.getAuthenticitySociety());
		}
		response.setProblem(eo.getProblem());
		response.setAdditionalMeasures(eo.getAdditionalMeasures());
		final ThreatMethod method = eo.getMethod() == null ? ThreatMethod.NONE : ThreatMethod.valueOf(eo.getMethod().name());
		response.setMethod(method);
		response.setElaboration(eo.getElaboration());
		if (method == ThreatMethod.NONE || method == ThreatMethod.ACCEPT) {
			response.setResidualRiskProbability(null);
			response.setResidualRiskConsequence(null);
		} else {
			response.setResidualRiskProbability(eo.getResidualRiskProbability());
			response.setResidualRiskConsequence(eo.getResidualRiskConsequence());
		}
	}

	private static void validateValues(final RiskThreatEO eo, final ThreatAssessment assessment, final Set<Integer> scale) {
		if (!eo.isNotRelevant()) {
			requireOnScale(scale, "probability", eo.getProbability());
			requireAssessed(assessment.isRegistered(), "registered", eo.getConfidentialityRegistered(), eo.getIntegrityRegistered(), eo.getAvailabilityRegistered());
			requireAssessed(assessment.isOrganisation(), "organisation", eo.getConfidentialityOrganisation(), eo.getIntegrityOrganisation(), eo.getAvailabilityOrganisation());
			requireAssessed(assessment.isSociety(), "society", eo.getConfidentialitySociety(), eo.getIntegritySociety(), eo.getAvailabilitySociety());
			requireAssessed(assessment.isSociety() && assessment.isAuthenticity(), "authenticity", eo.getAuthenticitySociety());
			requireOnScale(scale, "consequence",
					eo.getConfidentialityRegistered(), eo.getIntegrityRegistered(), eo.getAvailabilityRegistered(),
					eo.getConfidentialityOrganisation(), eo.getIntegrityOrganisation(), eo.getAvailabilityOrganisation(),
					eo.getConfidentialitySociety(), eo.getIntegritySociety(), eo.getAvailabilitySociety(), eo.getAuthenticitySociety());
		}
		requireOnScale(scale, "residualRiskProbability", eo.getResidualRiskProbability());
		requireOnScale(scale, "residualRiskConsequence", eo.getResidualRiskConsequence());
	}

	private static void requireAssessed(final boolean assessed, final String area, final Integer... values) {
		if (!assessed && Arrays.stream(values).anyMatch(value -> value != null)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The risk assessment does not assess " + area);
		}
	}

	private static void requireOnScale(final Set<Integer> scale, final String field, final Integer... values) {
		if (Arrays.stream(values).anyMatch(value -> value != null && !scale.contains(value))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The value of " + field + " is not on the scale, valid values are " + scale.stream().sorted().toList());
		}
	}

	private RiskThreatEO toEO(final ThreatCatalogThreat threat, final ThreatAssessmentResponse response) {
		final RiskThreatEO eo = response == null ? new RiskThreatEO() : threatMapper.toEO(response);
		eo.setCatalogThreatIdentifier(threat.getIdentifier());
		eo.setCatalogIdentifier(threat.getThreatCatalog().getIdentifier());
		eo.setThreatType(threat.getThreatType());
		eo.setDescription(threat.getDescription());
		eo.setSortKey(threat.getSortKey());
		eo.setPrecautionIds(precautionIds(response));
		return eo;
	}

	private RiskThreatEO toEO(final CustomThreat threat, final ThreatAssessmentResponse response) {
		final RiskThreatEO eo = response == null ? new RiskThreatEO() : threatMapper.toEO(response);
		eo.setCustomThreatId(threat.getId());
		eo.setThreatType(threat.getThreatType());
		eo.setDescription(threat.getDescription());
		eo.setPrecautionIds(precautionIds(response));
		return eo;
	}

	private List<Long> precautionIds(final ThreatAssessmentResponse response) {
		if (response == null) {
			return List.of();
		}
		return relationService.findRelatedToWithType(response, RelationType.PRECAUTION).stream()
				.map(relation -> relation.getRelationAType() == RelationType.PRECAUTION ? relation.getRelationAId() : relation.getRelationBId())
				.toList();
	}
}
