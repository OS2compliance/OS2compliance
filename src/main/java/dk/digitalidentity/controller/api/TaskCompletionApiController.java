package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ChoiceValueEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.TaskCompletionEO;
import dk.digitalidentity.model.api.TaskLogEO;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLog;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.DocumentService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.model.TaskCompletion;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/tasks/{id}")
@Tag(name = "Task completion resource")
@RequiredArgsConstructor
public class TaskCompletionApiController {
	private static final String RESULT_LIST = "control-result";

	private final TaskService taskService;
	private final UserService userService;
	private final ChoiceService choiceService;
	private final DocumentService documentService;

	@Operation(summary = "Complete a task or a control", description = "Works like completing a task in the user interface. The completion is logged, a control gets its next deadline, and the sub tasks of a one-off task are marked as completed or not. A one-off task can only be completed once, but a control can be completed again and again. A comment is required unless the result is that no error was found. The completedBy user is written on the log, since the API has no logged in user.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the task is already completed", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Task not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "complete", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void complete(@PathVariable final Long id, @Valid @RequestBody final TaskCompletionEO completionEO) {
		final Task task = findTask(id);
		final User user = Optional.ofNullable(completionEO.getCompletedBy().getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user who completed the task was not found"));
		final ChoiceValue result = findResult(completionEO.getResult());
		final Document document = completionEO.getDocumentId() == null ? null : documentService.get(completionEO.getDocumentId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The document was not found"));
		requireSubTasksOfTheTask(task, completionEO.getSubTasksCompleted());

		taskService.completeTask(task, new TaskCompletion(user, completionEO.getComment(), result, completionEO.getDateOfCompletion(),
				completionEO.getNextDeadline(), completionEO.getDocumentLink(), document, completionEO.getSubTasksCompleted()));
	}

	@Operation(summary = "List the completions of a task or a control", description = "The newest completion first")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The completions"),
			@ApiResponse(responseCode = "404", description = "Task not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "logs", produces = "application/json")
	public List<TaskLogEO> logs(@PathVariable final Long id) {
		return findTask(id).getLogs().stream()
				.sorted(Comparator.comparing(TaskLog::getCompleted, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(TaskLog::getId, Comparator.reverseOrder()))
				.map(TaskCompletionApiController::toEO)
				.toList();
	}

	private Task findTask(final Long id) {
		return taskService.findById(id)
				.filter(task -> !task.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
	}

	private ChoiceValue findResult(final ChoiceValueEO resultEO) {
		if (resultEO == null) {
			return null;
		}
		return choiceService.findChoiceValuesForListIdentifier(RESULT_LIST).stream()
				.filter(value -> value.getIdentifier().equals(resultEO.getIdentifier()))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The result is not a value of the choice list " + RESULT_LIST));
	}

	private static void requireSubTasksOfTheTask(final Task task, final List<Long> subTasksCompleted) {
		if (subTasksCompleted == null) {
			return;
		}
		final Set<Long> subTaskIds = task.getSubTasks().stream().map(SubTask::getId).collect(Collectors.toSet());
		if (!subTaskIds.containsAll(new HashSet<>(subTasksCompleted))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A sub task that was completed does not belong to the task");
		}
	}

	private static TaskLogEO toEO(final TaskLog taskLog) {
		return TaskLogEO.builder()
				.id(taskLog.getId())
				.name(taskLog.getName())
				.description(taskLog.getCurrentDescription())
				.completed(taskLog.getCompleted())
				.deadline(taskLog.getDeadline())
				.comment(taskLog.getComment())
				.result(taskLog.getTaskResult() == null ? null
						: ChoiceValueEO.builder().identifier(taskLog.getTaskResult().getIdentifier()).name(taskLog.getTaskResult().getCaption()).build())
				.documentationLink(taskLog.getDocumentationLink())
				.documentId(taskLog.getDocument() == null ? null : taskLog.getDocument().getId())
				.completedByName(taskLog.getResponsibleUserName())
				.completedByUserId(taskLog.getResponsibleUserUserId())
				.responsibleOuName(taskLog.getResponsibleOUName())
				.build();
	}
}
