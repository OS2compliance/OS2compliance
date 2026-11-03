package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.Constants;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLink;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.util.NullSafe.nullSafe;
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

			boolean responsibleChooseable = !isResponsible;

            final List<Relatable> relations = relationService.findAllRelatedTo(task);
			model.addAttribute("responsibleChooseable", responsibleChooseable);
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
		List<TaskLink> links = new ArrayList<>();
		for (TaskLink link : task.getLinks()) {
			links.add(new TaskLink(null, link.getUrl(), link.getName(), task));
		}
		defaultAndValidateStartDate(task);
		List<SubTask> subTasks = new ArrayList<>();
		for (SubTask subTask : task.getSubTasks()) {
			subTasks.add(new SubTask(null, subTask.getName(), subTask.isCompleted(), task));
		}
		task.setSubTasks(subTasks);
		task.setLinks(links);
		final Task savedTask = taskService.saveTask(task);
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

		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !taskService.isResponsibleFor(task)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
        if (calculateCompleted(task)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Opgaven er allerede udført");
        }

        if (task.getResponsibleUsers() == null || task.getResponsibleUsers().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en ansvarlig bruger");
        }
        if (task.getName() != null) {
            existingTask.setName(task.getName());
        }
        existingTask.setNotifyResponsible(task.getNotifyResponsible());
        existingTask.setIncludeInReport(task.getIncludeInReport());
        final boolean inProgress = Boolean.TRUE.equals(task.getInProgress());
        existingTask.setInProgress(inProgress);
        existingTask.setNote(inProgress ? task.getNote() : null);
		existingTask.setTaskDescriptionTemplate(task.getTaskDescriptionTemplate());
        // en valgt skabelon låser beskrivelsesfeltet, og låste felter sendes slet ikke med
        if (task.getOwnDescription() != null) {
            existingTask.setDescription(task.getOwnDescription());
        }
        defaultAndValidateStartDate(task);
        existingTask.setNextDeadline(task.getNextDeadline());
        existingTask.setStartDate(task.getStartDate());
        existingTask.setResponsibleOu(task.getResponsibleOu());
        existingTask.setDepartment(task.getDepartment());
        existingTask.setResponsibleUsers(task.getResponsibleUsers());
		existingTask.getNotificationReminders().clear();
		existingTask.getNotificationReminders().addAll(task.getNotificationReminders());
		existingTask.getSubTasks().clear();
		final Set<String> documentGeneratedUrls = existingTask.getLinks().stream()
			.filter(TaskLink::isDocumentGenerated)
			.map(TaskLink::getUrl)
			.collect(Collectors.toSet());
		existingTask.getLinks().clear();
		for (TaskLink link : task.getLinks()) {
			if (link.getUrl() != null && !link.getUrl().isBlank()) {
				link.setTask(existingTask);
				link.setDocumentGenerated(documentGeneratedUrls.contains(link.getUrl()));
				existingTask.getLinks().add(link);
			}
		}
		for (SubTask subTask : task.getSubTasks()) {
			if (subTask.getName() != null && !subTask.getName().isBlank()) {
				subTask.setTask(existingTask);
				existingTask.getSubTasks().add(subTask);
			}
		}

        if (existingTask.getTaskType().equals(TaskType.CHECK)) {
            existingTask.setRepetition(task.getRepetition());
        }

        taskService.saveTask(existingTask);

        return showIndex ? "redirect:/tasks" : "redirect:/tasks/" + existingTask.getId();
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
            final boolean completed = calculateCompleted(task);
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
        if (calculateCompleted(task)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Opgaven er allerede udført");
        }

        final String userUuid = SecurityUtil.getLoggedInUserUuid();
        final User user = userService.findByUuid(userUuid).orElse(null);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ingen bruger logget ind");
        }

		ChoiceValue result = null;
		if (dto.resultId() != null) {
			result = choiceValueService.findById(dto.resultId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid result"));
		}

		if (StringUtils.isEmpty(dto.comment().trim()) && !Objects.equals(result.getIdentifier(), Constants.CHOICE_LIST_TASK_RESULT_NO_ERROR_ID)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal angives en kommentar ved udførsel.");
		}

        final TaskLog taskLog = new TaskLog();
        taskLog.setName(task.getName());
        taskLog.setCompleted(dto.dateOfCompletion == null ? LocalDate.now() : dto.dateOfCompletion);
        taskLog.setDeadline(task.getNextDeadline());
        taskLog.setTask(task);
        taskLog.setCurrentDescription(task.getDescription());
        taskLog.setComment(dto.comment());
        taskLog.setResponsibleOUName(nullSafe(() -> task.getResponsibleOu().getName()));
        taskLog.setResponsibleUserName(user.getName());
        taskLog.setResponsibleUserUserId(user.getUserId());
        taskLog.setTaskResult(result);
		if (task.getSubTasks() != null && !task.getSubTasks().isEmpty()) {
			boolean isCheckType = task.getTaskType().equals(TaskType.CHECK);
			Set<Long> completedIds = isCheckType || dto.subTasksCompleted() == null ? Collections.emptySet() : new HashSet<>(dto.subTasksCompleted());

			for (SubTask subTask : task.getSubTasks()) {
				subTask.setCompleted(!isCheckType && completedIds.contains(subTask.getId()));
			}
		}

        if (!StringUtils.isEmpty(dto.documentLink().trim())) {
            taskLog.setDocumentationLink(dto.documentLink());
        }
        if (dto.documentRelation() != null) {
            taskLog.setDocument(documentService.get(dto.documentRelation()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Det valgte dokument kunne ikke findes.")));
        }
        taskService.completeTask(task, taskLog, dto.nextDeadline());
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

    private boolean calculateCompleted(final Task task) {
        boolean completedTask = false;
        if (task.getTaskType().equals(TaskType.TASK)) {
            if (!task.getLogs().isEmpty()) {
                completedTask = true;
            }
        }

        return completedTask;
    }

    private long calculateDaysAfterDeadline(final LocalDate deadline, final LocalDate completed) {
        long days = 0;
        if (deadline.isBefore(completed)) {
            days = DAYS.between(deadline, completed);
        }
        return days;
    }
}
