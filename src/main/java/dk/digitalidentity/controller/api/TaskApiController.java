package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.TaskApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.TaskCreateEO;
import dk.digitalidentity.model.api.TaskDescriptionTemplateEO;
import dk.digitalidentity.model.api.TaskEO;
import dk.digitalidentity.model.api.TaskUpdateEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLink;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.NotificationSetting;
import dk.digitalidentity.model.entity.enums.TaskRepetition;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.NotifyService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.tag.TagService;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.*;
import static dk.digitalidentity.model.entity.AbstractLink.withScheme;

@RestController
@RequestMapping(value = "/api/v1/tasks")
@Tag(name = "Tasks resource")
@RequiredArgsConstructor
public class TaskApiController {
	private static final String DESCRIPTION_TEMPLATE_LIST = "task-description-template";
	// OS2compliance links generated tasks to their source with these and uses them to keep revision dates in sync
	private static final Set<String> MANAGED_PROPERTY_KEYS = Set.of(
			ASSOCIATED_DOCUMENT_PROPERTY,
			ASSOCIATED_THREAT_ASSESSMENT_PROPERTY,
			ASSOCIATED_ASSET_DPIA_PROPERTY,
			ASSOCIATED_INSPECTION_PROPERTY);

	private final TaskService taskService;
	private final TaskApiMapper taskMapper;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final TagService tagService;
	private final ChoiceService choiceService;
	private final NotifyService notifyService;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch a task or control")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a task"),
			@ApiResponse(responseCode = "404", description = "Task not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public TaskEO read(@PathVariable final Long id) {
		return taskMapper.toEO(findTask(id));
	}

	@Operation(summary = "List all tasks and controls", description = "Tasks and controls are the same resource, use the type parameter to only get one of them. The result is ordered by id.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All tasks"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<TaskEO> list(@Parameter(description = "Only return tasks of this type") @RequestParam(value = "type", required = false) final TaskEO.TaskType type,
			@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		final TaskType taskType = type == null ? null : TaskType.valueOf(type.name());
		return taskMapper.toEO(taskService.getPagedNonDeleted(taskType, pageSize, page));
	}

	@Operation(summary = "Create a task or control", description = "Works like creating a task in the user interface, so the responsible users are notified by mail when notifyResponsible is true. The start date defaults to today. Repetition is only used by controls.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created task"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public TaskEO create(@Valid @RequestBody final TaskCreateEO taskCreateEO) {
		final Task task = new Task();
		task.setTaskType(TaskType.valueOf(taskCreateEO.getTaskType().name()));
		apply(taskCreateEO, task);
		final Task saved = taskService.saveTask(task);
		// The deadline status is calculated by the database, so the entity has to be reloaded to carry it
		entityManager.flush();
		entityManager.refresh(saved);
		notifyService.notifyTaskResponsible(saved);
		return taskMapper.toEO(saved);
	}

	@Operation(summary = "Update a task or control", description = "Updates a task, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Links, sub tasks, tags, reminders and properties are replaced by the lists sent. The task type cannot be changed, and a completed one-off task cannot be updated. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique. The properties linked_doc, linked_threat, linked_dpia and linked_asset are managed by OS2compliance, they are kept and cannot be set</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Task not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final TaskUpdateEO taskUpdateEO) {
		final Task task = findTask(id);
		if (task.getVersion() != taskUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		if (!task.getTaskType().name().equals(taskUpdateEO.getTaskType().name())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The task type cannot be changed");
		}
		if (task.getTaskType() == TaskType.TASK && !task.getLogs().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The task is already completed");
		}
		apply(taskUpdateEO, task);
		taskService.saveTask(task);
	}

	@Operation(summary = "Delete a task or control", description = "Deletes the task, including its relations and completion log")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Task not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		taskService.deleteById(findTask(id).getId());
	}

	private Task findTask(final Long id) {
		return taskService.findById(id)
				.filter(task -> !task.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
	}

	private void apply(final TaskCreateEO eo, final Task task) {
		task.setName(eo.getName());
		task.setResponsibleUsers(findUsers(eo.getResponsibleUsers()));
		task.setResponsibleOu(findOrganisationUnit(eo.getResponsibleOu(), "Responsible organisation unit not found"));
		task.setDepartment(findOrganisationUnit(eo.getDepartment(), "Department not found"));
		task.setStartDate(eo.getStartDate());
		task.setNextDeadline(eo.getNextDeadline());
		if (taskService.defaultStartDateAndCheckAfterDeadline(task)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date cannot be after the deadline");
		}
		task.setRepetition(task.getTaskType() == TaskType.CHECK ? toRepetition(eo.getRepetition()) : null);

		final ChoiceValue descriptionTemplate = findDescriptionTemplate(eo.getDescriptionTemplate());
		task.setTaskDescriptionTemplate(descriptionTemplate);
		// A chosen template locks the description, as it does in the user interface
		if (descriptionTemplate == null) {
			task.setDescription(eo.getDescription());
		}

		task.setNotifyResponsible(!Boolean.FALSE.equals(eo.getNotifyResponsible()));
		task.setIncludeInReport(Boolean.TRUE.equals(eo.getIncludeInReport()));
		final boolean inProgress = Boolean.TRUE.equals(eo.getInProgress());
		task.setInProgress(inProgress);
		task.setNote(inProgress ? eo.getNote() : null);

		task.getNotificationReminders().clear();
		if (eo.getNotificationReminders() != null) {
			eo.getNotificationReminders().forEach(reminder -> task.getNotificationReminders().add(NotificationSetting.valueOf(reminder.name())));
		}
		replaceLinks(eo, task);
		task.getSubTasks().clear();
		if (eo.getSubTasks() != null) {
			eo.getSubTasks().forEach(subTask -> task.getSubTasks().add(new SubTask(null, subTask.getName(), subTask.isCompleted(), task)));
		}
		task.getTags().clear();
		if (eo.getTags() != null) {
			eo.getTags().forEach(tag -> task.getTags().add(tagService.findById(tag.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag not found"))));
		}
		ApiProperties.replace(task, eo.getProperties(), MANAGED_PROPERTY_KEYS);
	}

	private void replaceLinks(final TaskCreateEO eo, final Task task) {
		final Set<String> documentGeneratedUrls = task.getLinks().stream()
				.filter(TaskLink::isDocumentGenerated)
				.map(TaskLink::getUrl)
				.collect(Collectors.toSet());
		task.getLinks().clear();
		if (eo.getLinks() != null) {
			eo.getLinks().forEach(link -> {
				final String url = withScheme(link.getUrl());
				task.getLinks().add(new TaskLink(null, url, link.getName(), documentGeneratedUrls.contains(url), task));
			});
		}
	}

	private Set<User> findUsers(final List<UserWriteEO> users) {
		return users.stream()
				.map(user -> Optional.ofNullable(user.getUuid())
						.flatMap(userService::findByUuid)
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible user not found")))
				.collect(Collectors.toSet());
	}

	private OrganisationUnit findOrganisationUnit(final OrganisationUnitEO eo, final String notFoundMessage) {
		if (eo == null || !StringUtils.hasText(eo.getUuid())) {
			return null;
		}
		return organisationService.findByUuid(eo.getUuid())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, notFoundMessage));
	}

	private ChoiceValue findDescriptionTemplate(final TaskDescriptionTemplateEO eo) {
		if (eo == null) {
			return null;
		}
		final ChoiceList templates = choiceService.findChoiceList(DESCRIPTION_TEMPLATE_LIST)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No task description templates found"));
		return templates.getValues().stream()
				.filter(value -> eo.getIdentifier().equals(value.getIdentifier()))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description template identifier is not valid"));
	}

	private static TaskRepetition toRepetition(final TaskEO.Repetition repetition) {
		return repetition == null ? null : TaskRepetition.valueOf(repetition.name());
	}
}
