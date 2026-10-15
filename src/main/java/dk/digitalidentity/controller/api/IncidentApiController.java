package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.IncidentApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.IncidentCreateEO;
import dk.digitalidentity.model.api.IncidentEO;
import dk.digitalidentity.model.api.IncidentResponseEO;
import dk.digitalidentity.model.api.IncidentUpdateEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.IncidentFieldResponse;
import dk.digitalidentity.model.entity.enums.IncidentType;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.IncidentService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.UserService;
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
import org.springframework.util.StringUtils;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/incidents")
@Tag(name = "Incidents resource")
@RequiredArgsConstructor
public class IncidentApiController {
	private final IncidentService incidentService;
	private final IncidentApiMapper incidentMapper;
	private final AssetService assetService;
	private final SupplierService supplierService;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch an incident")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get an incident"),
			@ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public IncidentEO read(@PathVariable final Long id) {
		return incidentMapper.toEO(findIncident(id));
	}

	@Operation(summary = "List all incidents", description = "The result is ordered by id")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All incidents"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<IncidentEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		return incidentMapper.toEO(incidentService.getPaged(pageSize, page));
	}

	@Operation(summary = "Create an incident", description = "The incident gets an answer for every question in the setup, see /incident-fields, and the answers sent are filled in. Unless it is a draft, all obligatory questions have to be answered. Assets and suppliers that are answered become related to the incident.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created incident"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public IncidentEO create(@Valid @RequestBody final IncidentCreateEO incidentCreateEO) {
		final Incident incident = new Incident();
		incident.setName(incidentCreateEO.getName());
		incident.setDraft(incidentCreateEO.isDraft());
		incidentService.addDefaultFieldResponses(incident);
		applyAnswers(incidentCreateEO.getResponses(), incident);
		final Incident saved = incidentService.create(incident);
		incidentService.ensureRelations(saved);
		// Creating the relations touches the incident, so its version has to settle before it is returned
		entityManager.flush();
		entityManager.refresh(saved);
		return incidentMapper.toEO(saved);
	}

	@Operation(summary = "Update an incident", description = "Updates an incident, the client should make a GET request first to ensure they have the newest version, update the answers they need and then call this method with the complete entity. Questions that are left out become unanswered. Old answers whose question has been deleted are kept.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final IncidentUpdateEO incidentUpdateEO) {
		final Incident incident = findIncident(id);
		if (incident.getVersion() != incidentUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		incident.setName(incidentUpdateEO.getName());
		incident.setDraft(incidentUpdateEO.isDraft());
		// Questions created after the incident was logged get an answer too, as they do in the user interface
		incidentService.updateResponseFields(id);
		applyAnswers(incidentUpdateEO.getResponses(), incident);
		incidentService.ensureRelations(incident);
	}

	@Operation(summary = "Delete an incident", description = "Deletes the incident and its relations")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Incident not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		incidentService.delete(findIncident(id));
	}

	private Incident findIncident(final Long id) {
		return incidentService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
	}

	private void applyAnswers(final List<IncidentResponseEO> requested, final Incident incident) {
		// Answers of deleted questions have no field, they are history and cannot be answered
		final Map<Long, IncidentFieldResponse> responsesByField = new HashMap<>();
		incident.getResponses().stream()
				.filter(response -> response.getIncidentField() != null)
				.forEach(response -> responsesByField.put(response.getIncidentField().getId(), response));

		final Map<Long, IncidentResponseEO> answersByField = new HashMap<>();
		for (final IncidentResponseEO answer : requested == null ? List.<IncidentResponseEO>of() : requested) {
			if (!responsesByField.containsKey(answer.getFieldId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown incident field " + answer.getFieldId());
			}
			if (answersByField.put(answer.getFieldId(), answer) != null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident field " + answer.getFieldId() + " is answered more than once");
			}
		}
		responsesByField.forEach((fieldId, response) -> applyAnswer(fieldId, response, answersByField.get(fieldId)));

		if (!incident.isDraft()) {
			requireObligatoryAnswers(incident);
		}
	}

	private void applyAnswer(final Long fieldId, final IncidentFieldResponse response, final IncidentResponseEO answer) {
		response.setAnswerText(null);
		response.setAnswerDate(null);
		response.setAnswerElementIds(new ArrayList<>());
		response.setAnswerChoiceValues(new ArrayList<>());
		if (answer == null) {
			return;
		}
		final IncidentType type = response.getIncidentType();
		requireMatchingAnswer(fieldId, type, answer);
		if (StringUtils.hasText(answer.getAnswerText())) {
			response.setAnswerText(answer.getAnswerText());
		}
		response.setAnswerDate(answer.getAnswerDate());
		if (!isEmpty(answer.getAnswerElements())) {
			requireAtMostOneForSingle(fieldId, type, answer.getAnswerElements());
			response.setAnswerElementIds(resolveElements(type, answer.getAnswerElements()));
		}
		if (!isEmpty(answer.getAnswerChoices())) {
			requireAtMostOneForSingle(fieldId, type, answer.getAnswerChoices());
			response.setAnswerChoiceValues(validChoices(fieldId, response, answer.getAnswerChoices()));
		}
	}

	// A question is answered in exactly one of the four answer fields, decided by its type
	private static void requireMatchingAnswer(final Long fieldId, final IncidentType type, final IncidentResponseEO answer) {
		final Set<String> given = new HashSet<>();
		if (StringUtils.hasText(answer.getAnswerText())) {
			given.add("answerText");
		}
		if (answer.getAnswerDate() != null) {
			given.add("answerDate");
		}
		if (!isEmpty(answer.getAnswerElements())) {
			given.add("answerElements");
		}
		if (!isEmpty(answer.getAnswerChoices())) {
			given.add("answerChoices");
		}
		given.remove(answerFieldOf(type));
		if (!given.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Incident field " + fieldId + " is of type " + type + " and is answered with " + answerFieldOf(type) + ", not " + given);
		}
	}

	private static String answerFieldOf(final IncidentType type) {
		return switch (type) {
			case TEXT, LINK -> "answerText";
			case DATE -> "answerDate";
			case ASSET, ASSETS, SUPPLIER, SUPPLIERS, USER, USERS, ORGANIZATION, ORGANIZATIONS -> "answerElements";
			case CHOICE_LIST, CHOICE_LIST_MULTIPLE -> "answerChoices";
		};
	}

	private static void requireAtMostOneForSingle(final Long fieldId, final IncidentType type, final List<String> values) {
		final boolean single = type == IncidentType.ASSET || type == IncidentType.SUPPLIER || type == IncidentType.USER
				|| type == IncidentType.ORGANIZATION || type == IncidentType.CHOICE_LIST;
		if (single && values.size() > 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident field " + fieldId + " of type " + type + " takes at most one answer");
		}
	}

	private List<String> resolveElements(final IncidentType type, final List<String> elements) {
		final List<String> resolved = new ArrayList<>();
		for (final String element : elements) {
			final String identifier = switch (type) {
				case ASSET, ASSETS -> String.valueOf(assetService.get(parseId(element))
						.orElseThrow(() -> notFound("Asset", element)).getId());
				case SUPPLIER, SUPPLIERS -> String.valueOf(supplierService.get(parseId(element))
						.filter(supplier -> !supplier.isDeleted())
						.orElseThrow(() -> notFound("Supplier", element)).getId());
				case USER, USERS -> userService.findByUuid(element)
						.orElseThrow(() -> notFound("User", element)).getUuid();
				case ORGANIZATION, ORGANIZATIONS -> organisationService.findByUuid(element)
						.orElseThrow(() -> notFound("Organisation unit", element)).getUuid();
				default -> throw new IllegalStateException("Type " + type + " has no elements");
			};
			if (!resolved.contains(identifier)) {
				resolved.add(identifier);
			}
		}
		return resolved;
	}

	private static List<String> validChoices(final Long fieldId, final IncidentFieldResponse response, final List<String> choices) {
		final List<String> allowed = response.getDefinedList() == null ? List.of() : response.getDefinedList();
		if (!allowed.containsAll(choices)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incident field " + fieldId + " only accepts " + allowed);
		}
		return new ArrayList<>(choices.stream().distinct().toList());
	}

	private static void requireObligatoryAnswers(final Incident incident) {
		final List<String> missing = incident.getResponses().stream()
				.filter(response -> response.getIncidentField() != null && response.getIncidentField().isObligatoryAnswer())
				.filter(IncidentApiController::isUnanswered)
				.map(IncidentFieldResponse::getQuestion)
				.toList();
		if (!missing.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "These questions have to be answered unless the incident is a draft: " + missing);
		}
	}

	private static boolean isUnanswered(final IncidentFieldResponse response) {
		return (response.getAnswerText() == null || response.getAnswerText().isEmpty())
				&& response.getAnswerDate() == null
				&& isEmpty(response.getAnswerElementIds())
				&& isEmpty(response.getAnswerChoiceValues());
	}

	private static boolean isEmpty(final List<String> values) {
		return values == null || values.isEmpty();
	}

	private static Long parseId(final String value) {
		try {
			return Long.valueOf(value);
		} catch (final NumberFormatException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'" + value + "' is not an ID");
		}
	}

	private static ResponseStatusException notFound(final String what, final String identifier) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, what + " not found: " + identifier);
	}
}
