package dk.digitalidentity.controller.api;

import dk.digitalidentity.exception.ThreatNotFoundException;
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

	@Operation(summary = "Replace the threats of a risk assessment", description = "Replaces the answers to all threats, so a threat that is left out is reset to unanswered: its values are removed and it is no longer marked as not relevant. The precautions and the controls of a threat are kept. Use the resource of a single threat to change one threat. A threat is identified by either catalogThreatIdentifier or customThreatId. The answer to a threat is replaced, so values that are left out are removed, and the overall assessment is calculated from the answers.")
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
			apply(eo, catalogThreat
					? threatAssessmentService.findOrCreateCatalogResponse(assessment, eo.getCatalogThreatIdentifier())
					: threatAssessmentService.findOrCreateCustomResponse(assessment, eo.getCustomThreatId()));
		}
		// A threat that is left out is reset to unanswered, the same as an answer without any values
		assessment.getThreatAssessmentResponses().stream()
				.filter(response -> !seen.contains(keyOf(response)))
				.forEach(response -> apply(new RiskThreatEO(), response));
		threatAssessmentService.saveAndRecalculate(assessment);
	}

	@Operation(summary = "Replace the answer to a threat of a catalog", description = "Replaces the answer to one threat of a selected catalog, so values that are left out are removed. The threat is given by the path, so catalogThreatIdentifier can be left out of the body. The other threats are not touched.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found, or the threat is not in a selected catalog", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "catalog/{threatIdentifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateCatalogThreat(@PathVariable final Long id, @PathVariable final String threatIdentifier, @Valid @RequestBody final RiskThreatEO eo) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		if (eo.getCustomThreatId() != null
				|| (eo.getCatalogThreatIdentifier() != null && !eo.getCatalogThreatIdentifier().equals(threatIdentifier))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The threat in the body is not the one in the path");
		}
		validateValues(eo, assessment, scaleService.getConsequenceScale().keySet());
		final ThreatAssessmentResponse response;
		try {
			response = threatAssessmentService.findOrCreateCatalogResponse(assessment, threatIdentifier);
		} catch (final ThreatNotFoundException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Threat not found in a selected catalog");
		}
		apply(eo, response);
		threatAssessmentService.saveAndRecalculate(assessment);
	}

	@Operation(summary = "Replace the answer to a custom threat", description = "Replaces the answer to one of the custom threats of the risk assessment, so values that are left out are removed. The threat is given by the path, so customThreatId can be left out of the body. The other threats are not touched.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment or custom threat not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "custom/{threatId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateCustomThreat(@PathVariable final Long id, @PathVariable final Long threatId, @Valid @RequestBody final RiskThreatEO eo) {
		final ThreatAssessment assessment = findInternalAssessment(id);
		if (eo.getCatalogThreatIdentifier() != null
				|| (eo.getCustomThreatId() != null && !eo.getCustomThreatId().equals(threatId))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The threat in the body is not the one in the path");
		}
		validateValues(eo, assessment, scaleService.getConsequenceScale().keySet());
		final ThreatAssessmentResponse response;
		try {
			response = threatAssessmentService.findOrCreateCustomResponse(assessment, threatId);
		} catch (final ThreatNotFoundException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Custom threat not found");
		}
		apply(eo, response);
		threatAssessmentService.saveAndRecalculate(assessment);
	}

	private static String keyOf(final ThreatAssessmentResponse response) {
		if (response.getThreatCatalogThreat() != null) {
			return "catalog:" + response.getThreatCatalogThreat().getIdentifier();
		}
		return "custom:" + (response.getCustomThreat() == null ? "unknown" : response.getCustomThreat().getId());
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

	private void apply(final RiskThreatEO eo, final ThreatAssessmentResponse response) {
		threatAssessmentService.setNotRelevant(response, eo.isNotRelevant());
		if (!eo.isNotRelevant()) {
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
		threatAssessmentService.setMethod(response, method);
		response.setElaboration(eo.getElaboration());
		if (method != ThreatMethod.NONE && method != ThreatMethod.ACCEPT) {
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
