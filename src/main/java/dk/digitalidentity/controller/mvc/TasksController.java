package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.exception.TaskCompletionException;
import dk.digitalidentity.exception.TaskUpdateException;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLog;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireCreateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireTask;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.ChoiceValueService;
import dk.digitalidentity.service.DocumentService;
import dk.digitalidentity.service.NotifyService;
import dk.digitalidentity.service.RelatableService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.model.TaskCompletion;
import dk.digitalidentity.service.model.TaskInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static java.time.temporal.ChronoUnit.DAYS;

@Slf4j
@Controller
@RequestMapping("tasks")
@RequireTask
@RequiredArgsConstructor
public class TasksController {
    private final RelatableService relatableService;
    private final RelationService relationService;
    private final UserService userService;
    private final DocumentService documentService;
    private final ThreatAssessmentService threatAssessmentService;
    private final TaskService taskService;
    private final NotifyService notifyService;
	private final ChoiceValueService choiceValueService;
	private final ChoiceService choiceService;

	@RequireReadOwnerOnly
    @GetMapping
    public String tasksList(Model model) {

        model.addAttribute("superuser", SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL));
        model.addAttribute("hasReadAll", SecurityUtil.isOperationAllowed(Roles.READ_ALL));
        return "tasks/index";
    }

	record ChoiceValueDTO(long id, String caption) {}

	@RequireUpdateOwnerOnly
    @GetMapping("form")
    public String form(final Model model, @RequestParam(name = "id", required = false) final Long id, @RequestParam(name = "relatedId", required = false) final Long relatedId) {
		ChoiceList choiceList = choiceService.findChoiceList("task-description-template")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		List<ChoiceValueDTO> values = new ArrayList<>();
		choiceList.getValues().forEach(choiceValue -> {
			values.add(new ChoiceValueDTO(choiceValue.getId(), choiceValue.getCaption()));
		});
		model.addAttribute("descriptionTemplates", values);
        if (id == null) {
			boolean creationAllowed = SecurityUtil.isOperationAllowed(Roles.CREATE_OWNER_ONLY);
			if (!creationAllowed) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}

			boolean responsibleChooseable = SecurityUtil.isOperationAllowed(Roles.CREATE_ALL);
			Task task = new Task();
			task.setStartDate(LocalDate.now());
			if (!responsibleChooseable) {
				task.setResponsibleUsers(Set.of(
						userService.findByUuid(SecurityUtil.getLoggedInUserUuid())
						.orElseThrow())
				);
			}
			model.addAttribute("responsibleChooseable", responsibleChooseable);
			model.addAttribute("deadlineLocked", false);
            model.addAttribute("task",task);
			model.addAttribute("formId", "taskCreateForm");
			model.addAttribute("formTitle", "Ny opgave");
			model.addAttribute("action", "/tasks/create");
			List<Relatable> relations = relatedId == null
					? Collections.emptyList()
					: relatableService.findById(relatedId).map(List::of).orElse(Collections.emptyList());
			model.addAttribute("relations", relations);
			model.addAttribute("isEditing", false);
        } else {
            final Task task = taskService.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

			boolean isResponsible = taskService.isResponsibleFor(task);
			if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !isResponsible) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}

			// begrænsede brugere må hverken ændre ansvarlig eller deadline
			boolean responsibleChooseable = !isResponsible && !SecurityUtil.isLimitedUser();

            final List<Relatable> relations = relationService.findAllRelatedTo(task);
			model.addAttribute("responsibleChooseable", responsibleChooseable);
			model.addAttribute("deadlineLocked", SecurityUtil.isLimitedUser());
            model.addAttribute("task", task);
            model.addAttribute("formId", "taskEditForm");
            model.addAttribute("formTitle", "Rediger opgave");
            model.addAttribute("relations", relations);
            model.addAttribute("action", "/tasks/edit?showIndex=true");
			model.addAttribute("isEditing", true);
        }
        return "tasks/form";
    }

    @RequireReadOwnerOnly
    @GetMapping("link-row")
    public String linkRow() {
        return "fragments/linkRow :: linkRow(link=null, index=0, prefix='links')";
    }

	@RequireCreateOwnerOnly
	@Transactional
	@PostMapping("create")
	public String formCreate(@Valid @ModelAttribute final Task task,
			@RequestParam(name = "relations", required = false) final Set<Long> relations,
			@RequestParam(name = "taskRiskId", required = false) final Long riskId,
			@RequestParam(name = "riskCustomId", required = false) final Long riskCustomId,
			@RequestParam(name = "riskCatalogIdentifier", required = false) final String riskCatalogIdentifier) {
		final Task savedTask;
		try {
			savedTask = taskService.createTask(task.getTaskType(), toInput(task, true));
		} catch (final TaskUpdateException e) {
			throw toBadRequest(e);
		}
		relationService.setRelationsAbsolute(savedTask, relations);

		if (riskId != null) {
			threatAssessmentService.handleTaskRiskAssociation(savedTask, riskId, riskCustomId, riskCatalogIdentifier);
		}

		notifyService.notifyTaskResponsible(savedTask);

		return "redirect:/tasks/"+savedTask.getId();
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("edit")
	public String formEdit(@ModelAttribute final Task task, @RequestParam(value = "showIndex", required = false, defaultValue = "false") final Boolean showIndex) {
		final Task existingTask = taskService.findById(task.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !taskService.isResponsibleFor(existingTask)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (SecurityUtil.isLimitedUser()) {
			// begrænsede brugere må hverken ændre ansvarlig eller deadline, så de eksisterende værdier bevares
			task.setResponsibleUsers(existingTask.getResponsibleUsers());
			task.setResponsibleOu(existingTask.getResponsibleOu());
			task.setNextDeadline(existingTask.getNextDeadline());
		}
		if (task.getResponsibleUsers() == null || task.getResponsibleUsers().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en ansvarlig bruger");
		}

		try {
			taskService.updateTask(existingTask, toInput(task, false));
		} catch (final TaskUpdateException e) {
			throw toBadRequest(e);
		}

		return showIndex ? "redirect:/tasks" : "redirect:/tasks/" + existingTask.getId();
	}

	private TaskInput toInput(final Task form, final boolean includeTags) {
		return new TaskInput(form.getName(), form.getResponsibleUsers(), form.getResponsibleOu(), form.getDepartment(),
				form.getStartDate(), form.getNextDeadline(), form.getRepetition(), form.getTaskDescriptionTemplate(),
				form.getOwnDescription(), form.getNotifyResponsible(), form.getIncludeInReport(), form.getInProgress(),
				form.getNote(), form.getNotificationReminders(),
				form.getLinks().stream().map(link -> new TaskInput.LinkInput(link.getUrl(), link.getName())).toList(),
				form.getSubTasks().stream().map(subTask -> new TaskInput.SubTaskInput(subTask.getName(), subTask.isCompleted())).toList(),
				// The edit form leaves the tags alone, they are changed on their own
				includeTags ? form.getTags() : null);
	}

	private ResponseStatusException toBadRequest(final TaskUpdateException e) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, switch (e.getReason()) {
			case ALREADY_COMPLETED -> "Opgaven er allerede udført";
			case START_DATE_AFTER_DEADLINE -> "Startdato kan ikke være efter deadline";
		});
	}

    record LogDTO(String comment, String description, String documentationLink, String documentName, Long documentId, String performedBy, LocalDate completedDate, LocalDate deadline, long daysAfterDeadline, ChoiceValue taskResult) {}
    record CompletionFormDTO(@NotNull Long taskId, @NotNull String comment, @DateTimeFormat(pattern = "dd/MM-yyyy") LocalDate dateOfCompletion, @DateTimeFormat(pattern = "dd/MM-yyyy") LocalDate nextDeadline, String documentLink, Long documentRelation, Long resultId, List<Long> subTasksCompleted) {}
    @RequireReadOwnerOnly
	@GetMapping("{id}")
    public String form(final Model model, @PathVariable final long id, @RequestParam(name = "referral", required = false) String referral) {
        final Task task = taskService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.READ_ALL) && !taskService.isResponsibleFor(task)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        model.addAttribute("task", task);
		model.addAttribute("oversightAsset", taskService.findOversightAsset(task));
        model.addAttribute("changeableTask", (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) || taskService.isResponsibleFor(task)));
		ChoiceList list = choiceService.findChoiceList("task-description-template").orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Could not find Task description template choices"));
		List<ChoiceValue> values = list.getValues().stream().toList();

		model.addAttribute("taskDescriptionTemplates", values);
        model.addAttribute("relations", relationService.findRelationsAsListDTO(task, false));
        model.addAttribute("completionForm", new CompletionFormDTO(task.getId(), "", null, null, "", null, null, null));
		model.addAttribute("possibleResults", choiceService.findChoiceValuesForListIdentifier("control-result"));

        if (task.getTaskType().equals(TaskType.TASK)) {
            final boolean completed = taskService.isCompleted(task);
            model.addAttribute("completed", completed);
            // only tasks of type TASK can be completed and that type will always only have one tasklog as they can only be completed once
            if (completed) {
                final TaskLog taskLog = task.getLogs().stream().findFirst().orElse(null);
                if (taskLog == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
                }
                final long daysAfterDeadline = calculateDaysAfterDeadline(taskLog.getDeadline(), taskLog.getCompleted());
                model.addAttribute("taskLog", new LogDTO(
                    taskLog.getComment(),
                    taskLog.getCurrentDescription(),
                    taskLog.getDocumentationLink(),
                    taskLog.getDocument() == null ? null : taskLog.getDocument().getName(),
					taskLog.getDocument() == null ? null : taskLog.getDocument().getId(),
                    taskLog.getResponsibleUserUserId() + ", " + taskLog.getResponsibleOUName(),
                    taskLog.getCompleted(),
					taskLog.getDeadline(),
					daysAfterDeadline,
					taskLog.getTaskResult()
				));
            }
        } else if (task.getTaskType().equals(TaskType.CHECK)) {
            final List<LogDTO> taskLogs = new ArrayList<>();
            for (final TaskLog taskLog : task.getLogs()) {
                final long daysAfterDeadline = calculateDaysAfterDeadline(taskLog.getDeadline(), taskLog.getCompleted());
                taskLogs.add(new LogDTO(taskLog.getComment(),
                    taskLog.getCurrentDescription(),
                    taskLog.getDocumentationLink(),
                    taskLog.getDocument() == null ? null : taskLog.getDocument().getName(),
                    taskLog.getDocument() == null ? null : taskLog.getDocument().getId(),
                    taskLog.getResponsibleUserName() + ", " + taskLog.getResponsibleOUName(), taskLog.getCompleted(), taskLog.getDeadline(), daysAfterDeadline, taskLog.getTaskResult()));
            }

            taskLogs.sort(Comparator.comparing(LogDTO :: completedDate).reversed());
            model.addAttribute("taskLogs", taskLogs);
        }

        return "tasks/view";
    }

	@RequireReadOwnerOnly
    @GetMapping("{id}/timeline")
    public String taskTimeline(final Model model, @PathVariable final long id,
                               @RequestParam(value = "from", required = false) final LocalDate from,
                               @RequestParam(value = "to", required = false) final LocalDate to) {
        final Task task = taskService.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.READ_ALL) && !taskService.isResponsibleFor(task)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        final List<TaskLog> taskLogs = taskService.logsBetween(task, from, to);
        model.addAttribute("taskLogs", taskLogs);
        return "tasks/viewTimeline";
    }

    @RequireDeleteOwnerOnly
    @DeleteMapping("{id}")
    @ResponseStatus(value = HttpStatus.OK)
    @Transactional
    public void taskDelete(@PathVariable final String id) {
        final Long lid = Long.valueOf(id);

		Task task = taskService.findById(lid)
				.orElseThrow();
		if (!SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) && !taskService.isResponsibleFor(task)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        taskService.deleteById(lid);
    }

    @SuppressWarnings("ClassEscapesDefinedScope")
	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("complete/stay")
    public ResponseEntity<String> completeTaskStaying(@Valid @ModelAttribute final CompletionFormDTO dto, @RequestParam(name = "referral", required = false) String referral) {
        completeTaskInternal(dto);
        return ResponseEntity.ok(resolveReferralUrl(referral));
    }

    @SuppressWarnings("ClassEscapesDefinedScope")
	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("complete")
    public String completeTask(@Valid @ModelAttribute final CompletionFormDTO dto) {
        completeTaskInternal(dto);
        return "redirect:/tasks";
    }

    private String resolveReferralUrl(final String referral) {
        if (StringUtils.isBlank(referral)) {
            return "/tasks";
        }

        final String type = StringUtils.substringBefore(referral, "-");
        final String id = StringUtils.substringAfter(referral, "-");

        return switch (type) {
            case "dashboard" -> "/dashboard";
            case "asset" -> "/assets/" + id;
            case "register" -> "/registers/" + id;
            default -> "/tasks";
        };
    }

	private Task completeTaskInternal(final CompletionFormDTO dto) {
		final Task task = taskService.findById(dto.taskId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !taskService.isResponsibleFor(task)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		final User user = userService.findByUuid(SecurityUtil.getLoggedInUserUuid())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Ingen bruger logget ind"));
		final ChoiceValue result = dto.resultId() == null ? null : choiceValueService.findById(dto.resultId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid result"));
		final Document document = dto.documentRelation() == null ? null : documentService.get(dto.documentRelation())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Det valgte dokument kunne ikke findes."));

		// begrænsede brugere må ikke ændre deadline, så næste deadline følger opgavens gentagelse
		final LocalDate nextDeadline = SecurityUtil.isLimitedUser() ? null : dto.nextDeadline();
		try {
			taskService.completeTask(task, new TaskCompletion(user, dto.comment(), result, dto.dateOfCompletion(),
					nextDeadline, dto.documentLink(), document, dto.subTasksCompleted()));
		} catch (final TaskCompletionException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, switch (e.getReason()) {
				case ALREADY_COMPLETED -> "Opgaven er allerede udført";
				case COMMENT_REQUIRED -> "Der skal angives en kommentar ved udførsel.";
			});
		}
		return task;
	}

    @RequireReadOwnerOnly
    @GetMapping("{id}/next-deadline-preview")
    @ResponseBody
    public LocalDate nextDeadlinePreview(@PathVariable("id") final long id,
            @RequestParam("dateOfCompletion") @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate dateOfCompletion) {
        final Task task = taskService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return taskService.previewNextDeadline(task, dateOfCompletion);
    }

	@RequireCreateAll
    @GetMapping("{id}/copy")
    public String taskCopyDialog(final Model model, @PathVariable("id") final long id) {
        final Task task = taskService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final List<Relatable> relations = relationService.findAllRelatedTo(task);

        model.addAttribute("task", task);
        model.addAttribute("relations", relations);
        return "tasks/copyForm";
    }

	@RequireCreateAll
	@Transactional
	@PostMapping("{id}/copy")
	public String performTaskCopyDialog(@PathVariable("id") final long ignoredId,
			@Valid @ModelAttribute final Task taskForm,
			@RequestParam(name = "relations", required = false) final List<Long> relations
	) {
		defaultAndValidateStartDate(taskForm);
		final Task task = taskService.copyTask(taskForm);
		setupRelations(task, relations);
		if (task.getSubTasks() == null) {
			task.setSubTasks(new ArrayList<>());
		} else {
			task.getSubTasks().clear();
		}

		for (SubTask subTask : taskForm.getSubTasks()) {
			if (subTask.getName() != null && !subTask.getName().trim().isEmpty()) {
				SubTask newSubTask = new SubTask();
				newSubTask.setName(subTask.getName());
				newSubTask.setCompleted(subTask.isCompleted());
				newSubTask.setTask(task);
				task.getSubTasks().add(newSubTask);
			}
		}
		taskService.saveTask(task);

		notifyService.notifyTaskResponsible(task);
		return "redirect:/tasks/" + task.getId();
	}

    private void defaultAndValidateStartDate(final Task task) {
        if (taskService.defaultStartDateAndCheckAfterDeadline(task)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Startdato kan ikke være efter deadline");
        }
    }

    private void setupRelations(final Task task, final List<Long> relations) {
        final List<Relatable> relatables = relatableService.findAllById(relations);
        relatables.forEach(r -> relationService.addRelation(r, task));
    }

    private long calculateDaysAfterDeadline(final LocalDate deadline, final LocalDate completed) {
        long days = 0;
        if (deadline.isBefore(completed)) {
            days = DAYS.between(deadline, completed);
        }
        return days;
    }
}
