package dk.digitalidentity.controller.api;

import dk.digitalidentity.event.IncidentFieldsUpdatedEvent;
import dk.digitalidentity.mapping.IncidentApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.IncidentFieldEO;
import dk.digitalidentity.model.api.IncidentFieldWriteEO;
import dk.digitalidentity.model.entity.IncidentField;
import dk.digitalidentity.model.entity.enums.IncidentType;
import dk.digitalidentity.service.IncidentService;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/incident-fields")
@Tag(name = "Incident fields resource")
@RequiredArgsConstructor
public class IncidentFieldApiController {
	private final IncidentService incidentService;
	private final IncidentApiMapper incidentMapper;
	private final ApplicationEventPublisher eventPublisher;

	@Operation(summary = "List the incident questions", description = "The IDs of the questions are used as fieldId when answering them on an incident. Ordered like the incident form.")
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
		return incidentMapper.toEO(findField(id));
	}

	@Operation(summary = "Create an incident question", description = "The question is placed last in the incident form, use move-up to move it. Incidents that were logged within the last six months get an answer for it shortly after, like in the user interface. Questions have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created question"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public IncidentFieldEO create(@Valid @RequestBody final IncidentFieldWriteEO fieldEO) {
		final IncidentField field = new IncidentField();
		apply(fieldEO, field);
		field.setSortKey(incidentService.nextIncidentFieldSortKey());
		final IncidentField saved = incidentService.save(field);
		publishFieldsUpdatedAfterCommit();
		return incidentMapper.toEO(saved);
	}

	@Operation(summary = "Update an incident question", description = "Replaces the question, so fields that are left out are cleared. The order cannot be changed here, use move-up and move-down. Incidents that have already been logged keep the type they were logged with, but get new choices added to their lists.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final IncidentFieldWriteEO fieldEO) {
		final IncidentField field = findField(id);
		apply(fieldEO, field);
		incidentService.save(field);
		publishFieldsUpdatedAfterCommit();
	}

	@Operation(summary = "Delete an incident question", description = "Deletes the question. Incidents that have been logged keep their answers, but the answers no longer point at a question, so they have no fieldId.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		incidentService.deleteField(findField(id));
	}

	@Operation(summary = "Move an incident question up", description = "Swaps places with the question above it. Nothing happens if it is already first.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{id}/move-up")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveUp(@PathVariable final Long id) {
		incidentService.reorderField(findField(id), false);
	}

	@Operation(summary = "Move an incident question down", description = "Swaps places with the question below it. Nothing happens if it is already last.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{id}/move-down")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveDown(@PathVariable final Long id) {
		incidentService.reorderField(findField(id), true);
	}

	private IncidentField findField(final Long id) {
		return incidentService.findField(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident field not found"));
	}

	private static void apply(final IncidentFieldWriteEO eo, final IncidentField field) {
		final IncidentType type = IncidentType.valueOf(eo.getType().name());
		field.setQuestion(eo.getQuestion());
		field.setIncidentType(type);
		field.setIndexColumnName(StringUtils.hasText(eo.getIndexColumnName()) ? eo.getIndexColumnName() : null);
		field.setDefinedList(definedListOf(eo, type));
		field.setObligatoryAnswer(eo.isObligatoryAnswer());
	}

	private static List<String> definedListOf(final IncidentFieldWriteEO eo, final IncidentType type) {
		if (type != IncidentType.CHOICE_LIST && type != IncidentType.CHOICE_LIST_MULTIPLE) {
			return new ArrayList<>();
		}
		final List<String> choices = eo.getDefinedList() == null ? List.of() : eo.getDefinedList();
		if (choices.isEmpty() || choices.stream().anyMatch(choice -> !StringUtils.hasText(choice))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A question of type " + type + " needs at least one choice, and every choice needs a text");
		}
		return new ArrayList<>(choices.stream().distinct().toList());
	}

	// The handler runs on another thread and reads the questions from the database, so it has to wait for the commit
	private void publishFieldsUpdatedAfterCommit() {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			eventPublisher.publishEvent(new IncidentFieldsUpdatedEvent());
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				eventPublisher.publishEvent(new IncidentFieldsUpdatedEvent());
			}
		});
	}
}
