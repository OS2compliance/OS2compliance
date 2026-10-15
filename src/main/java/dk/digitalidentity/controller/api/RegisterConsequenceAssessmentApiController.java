package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.ConsequenceAssessmentApiMapper;
import dk.digitalidentity.model.api.ConsequenceAssessmentColumnEO;
import dk.digitalidentity.model.api.ConsequenceAssessmentEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.ConsequenceAssessment;
import dk.digitalidentity.model.entity.OrganisationAssessmentColumn;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.enums.RiskAssessment;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.ScaleService;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping(value = "/api/v1/registers/{id}/consequence-assessment")
@Tag(name = "Register consequence assessment resource")
@RequiredArgsConstructor
public class RegisterConsequenceAssessmentApiController {
	private static final String COLUMN_LIST = "organisation-assessment-columns";

	private final RegisterService registerService;
	private final ConsequenceAssessmentApiMapper consequenceAssessmentMapper;
	private final ScaleService scaleService;
	private final ApiChoiceValues choiceValues;

	@Operation(summary = "Fetch the consequence assessment of a register")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The consequence assessment"),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public ConsequenceAssessmentEO read(@PathVariable final Long id) {
		final ConsequenceAssessment assessment = Optional.ofNullable(findRegister(id).getConsequenceAssessment()).orElseGet(ConsequenceAssessment::new);
		return consequenceAssessmentMapper.toEO(assessment);
	}

	@Operation(summary = "Update the consequence assessment of a register", description = "Replaces the consequence assessment, so values and columns that are left out are cleared. The overall assessment is calculated from the highest value, and when columns are sent the organisation values are calculated from them. The consequence assessment is created together with the register, so there is nothing to create or delete. It has no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final ConsequenceAssessmentEO consequenceAssessmentEO) {
		final Register register = findRegister(id);
		final Map<Integer, String> scale = scaleService.getConsequenceScale();
		validate(consequenceAssessmentEO, scale.keySet());
		if (register.getConsequenceAssessment() == null) {
			// Saving a register creates the consequence assessment it is missing
			registerService.save(register);
		}
		final ConsequenceAssessment assessment = register.getConsequenceAssessment();
		apply(consequenceAssessmentEO, assessment);
		replaceColumns(consequenceAssessmentEO.getOrganisationColumns(), assessment);
		deriveOrganisationValues(assessment);
		assessment.setAssessment(overallAssessment(assessment, scale));
	}

	private Register findRegister(final Long id) {
		return registerService.findNotDeleted(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Register not found"));
	}

	private void validate(final ConsequenceAssessmentEO eo, final Set<Integer> scale) {
		final List<Integer> values = new ArrayList<>(Arrays.asList(
				eo.getConfidentialityRegistered(), eo.getIntegrityRegistered(), eo.getAvailabilityRegistered(),
				eo.getConfidentialityOrganisation(), eo.getIntegrityOrganisation(), eo.getAvailabilityOrganisation(),
				eo.getConfidentialitySociety(), eo.getIntegritySociety(), eo.getAvailabilitySociety(), eo.getAuthenticitySociety()));
		if (eo.getOrganisationColumns() != null) {
			final Set<String> identifiers = new HashSet<>();
			for (final ConsequenceAssessmentColumnEO column : eo.getOrganisationColumns()) {
				choiceValues.requireIdentifier(column.getIdentifier(), "Organisation column identifier is not valid", COLUMN_LIST);
				if (!identifiers.add(column.getIdentifier())) {
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An organisation column can only be sent once");
				}
				values.addAll(Arrays.asList(column.getAvailability(), column.getIntegrity(), column.getConfidentiality()));
			}
		}
		if (values.stream().anyMatch(value -> value != null && !scale.contains(value))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A consequence value is not on the scale, valid values are " + scale.stream().sorted().toList());
		}
	}

	private static void apply(final ConsequenceAssessmentEO eo, final ConsequenceAssessment assessment) {
		assessment.setConfidentialityRegistered(eo.getConfidentialityRegistered());
		assessment.setIntegrityRegistered(eo.getIntegrityRegistered());
		assessment.setAvailabilityRegistered(eo.getAvailabilityRegistered());
		assessment.setRegisteredReason(eo.getRegisteredReason());
		assessment.setConfidentialityOrganisation(eo.getConfidentialityOrganisation());
		assessment.setIntegrityOrganisation(eo.getIntegrityOrganisation());
		assessment.setAvailabilityOrganisation(eo.getAvailabilityOrganisation());
		assessment.setOrganisationReason(eo.getOrganisationReason());
		assessment.setConfidentialitySociety(eo.getConfidentialitySociety());
		assessment.setIntegritySociety(eo.getIntegritySociety());
		assessment.setAvailabilitySociety(eo.getAvailabilitySociety());
		assessment.setAuthenticitySociety(eo.getAuthenticitySociety());
		assessment.setSocietyReason(eo.getSocietyReason());
	}

	// Like the user interface, columns are matched on their choice value so existing ones are updated in place
	private void replaceColumns(final List<ConsequenceAssessmentColumnEO> requested, final ConsequenceAssessment assessment) {
		final List<ConsequenceAssessmentColumnEO> columns = requested == null ? List.of() : requested;
		final Set<String> requestedIdentifiers = columns.stream().map(ConsequenceAssessmentColumnEO::getIdentifier).collect(Collectors.toSet());
		assessment.getOrganisationAssessmentColumns().removeIf(column -> !requestedIdentifiers.contains(column.getChoiceValue().getIdentifier()));
		final Map<String, OrganisationAssessmentColumn> existing = assessment.getOrganisationAssessmentColumns().stream()
				.collect(Collectors.toMap(column -> column.getChoiceValue().getIdentifier(), Function.identity()));
		for (final ConsequenceAssessmentColumnEO column : columns) {
			final OrganisationAssessmentColumn target = existing.computeIfAbsent(column.getIdentifier(), identifier -> {
				final OrganisationAssessmentColumn created = OrganisationAssessmentColumn.builder()
						.choiceValue(choiceValues.find(COLUMN_LIST, identifier, "Organisation column identifier is not valid"))
						.consequenceAssessment(assessment)
						.build();
				assessment.getOrganisationAssessmentColumns().add(created);
				return created;
			});
			target.setAvailability(column.getAvailability());
			target.setIntegrity(column.getIntegrity());
			target.setConfidentiality(column.getConfidentiality());
		}
	}

	// As in the user interface, the organisation values are the highest value of the columns
	private static void deriveOrganisationValues(final ConsequenceAssessment assessment) {
		final List<OrganisationAssessmentColumn> columns = assessment.getOrganisationAssessmentColumns();
		if (columns.isEmpty()) {
			return;
		}
		assessment.setConfidentialityOrganisation(highest(columns.stream().map(OrganisationAssessmentColumn::getConfidentiality)));
		assessment.setIntegrityOrganisation(highest(columns.stream().map(OrganisationAssessmentColumn::getIntegrity)));
		assessment.setAvailabilityOrganisation(highest(columns.stream().map(OrganisationAssessmentColumn::getAvailability)));
	}

	// The colour of the highest value on the scale, like the user interface does before saving
	private static RiskAssessment overallAssessment(final ConsequenceAssessment assessment, final Map<Integer, String> scale) {
		final Integer highest = highest(Stream.of(
				assessment.getConfidentialityRegistered(), assessment.getIntegrityRegistered(), assessment.getAvailabilityRegistered(),
				assessment.getConfidentialityOrganisation(), assessment.getIntegrityOrganisation(), assessment.getAvailabilityOrganisation(),
				assessment.getConfidentialitySociety(), assessment.getIntegritySociety(), assessment.getAvailabilitySociety(), assessment.getAuthenticitySociety()));
		if (highest == null || highest <= 0) {
			return null;
		}
		return switch (scale.get(highest)) {
			case "GRØN" -> RiskAssessment.GREEN;
			case "GUL" -> RiskAssessment.YELLOW;
			case "ORANGE" -> RiskAssessment.ORANGE;
			default -> RiskAssessment.RED;
		};
	}

	private static Integer highest(final Stream<Integer> values) {
		return values.filter(Objects::nonNull).max(Integer::compare).orElse(null);
	}
}
