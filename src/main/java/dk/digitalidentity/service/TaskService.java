package dk.digitalidentity.service;

import dk.digitalidentity.dao.DPIADao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.TaskDao;
import dk.digitalidentity.dao.TaskLogDao;
import dk.digitalidentity.dao.TaskPredicates;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.grid.QueryPredicateBuilder;
import dk.digitalidentity.dao.grid.TaskGridDao;
import dk.digitalidentity.exception.TaskCompletionException;
import dk.digitalidentity.exception.TaskUpdateException;
import dk.digitalidentity.model.dto.StatusCombination;
import dk.digitalidentity.model.dto.TaskDateFilter;
import dk.digitalidentity.model.dto.TaskListDTO;
import dk.digitalidentity.model.dto.TaskLogDeadlineDTO;
import dk.digitalidentity.model.dto.enums.StatusColor;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLink;
import dk.digitalidentity.model.entity.TaskLog;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.NotificationSetting;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.TaskRepetition;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.grid.TaskGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.model.TaskCompletion;
import dk.digitalidentity.service.model.TaskDTO;
import dk.digitalidentity.service.model.TaskInput;
import dk.digitalidentity.service.tag.TagableService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.*;
import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;
import static dk.digitalidentity.model.entity.AbstractLink.withScheme;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskService implements TagableService<Task> {
    /**
     * Orders tasks oldest first, so {@code max()} yields the newest. When an asset carries several
     * auto-generated tasks for the same obligation (historic duplicates), the newest one is the live
     * one — it was created by the most recent import and is the one the responsible user was notified
     * about — while the older ones are abandoned leftovers. Every selector that has to choose between
     * such duplicates must use this same rule, otherwise one code path books work onto a task another
     * path considers dead.
     */
    public static final Comparator<Task> NEWEST_FIRST = Comparator
            .comparing(Task::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(Task::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    private final DocumentDao documentDao;
    private final ThreatAssessmentDao threatAssessmentDao;
    private final DPIADao dpiaDao;
    private final TaskDao taskDao;
    private final TaskLogDao taskLogDao;
	private final TaskGridDao taskGridDao;
    private final RelationService relationService;
    private final RelatableService relatableService;

	public boolean isResponsibleFor(Task task) {
		return task.getResponsibleUsers().stream()
				.map(User::getUuid)
				.anyMatch(SecurityUtil.getPrincipalUuid()::equals);
	}

	/**
	 * Defaults a null startDate to today, then reports whether the (possibly defaulted) startDate is
	 * after nextDeadline. Callers are responsible for translating a {@code true} result into their own
	 * transport-specific error response.
	 */
	public boolean defaultStartDateAndCheckAfterDeadline(final Task task) {
		if (task.getStartDate() == null) {
			task.setStartDate(LocalDate.now());
		}
		return task.getNextDeadline() != null && task.getStartDate().isAfter(task.getNextDeadline());
	}

    public List<Task> findAll() {
        return taskDao.findAll();
    }

	public List<Task> findAllTasks() {
		return taskDao.finAllTasks();
	}

    public void saveAll(final List<Task> all) {
        taskDao.saveAll(all);
    }

    public Optional<Task> findById(final Long id) {
        return taskDao.findById(id);
    }

    /** Aabne DBS-tilsynsopgaver uden ansvarlig - kandidater til backfill, se DBSService. */
    public List<Task> findOpenDbsTasksWithoutResponsible() {
        return taskDao.findOpenTasksWithoutResponsibleByNameContaining(DBS_TASK_NAME_MARKER);
    }

    public List<Task> findRelatedTasks(final Relatable relatable, final Predicate<Task> taskPredicate) {
        final List<Relation> relations = relationService.findRelatedToWithType(relatable, RelationType.TASK);
        return relations.stream()
            .map(r -> r.getRelationAType().equals(RelationType.TASK) ? r.getRelationAId() : r.getRelationBId())
            .map(taskDao::findById)
            .filter(Optional::isPresent)
            .map(Optional::get)
            .filter(taskPredicate)
            .toList();
    }

    public List<Task> findTaskWithProperty(final String propertyName, final String propertyValue) {
        return taskDao.findByProperty(propertyName, propertyValue);
    }

    @Transactional
    public List<Task> allTasksWithTag(final Long tagId) {
        return taskDao.findByTag(tagId);
    }

    /**
     * Finds all tasks ith the given deadline, which has notification enabled
     * @param deadline a deadline
     * @return A list of tasks
     */
    @Transactional
    public List<Task> getTasksWithDeadLineAtAndTaskNotificationOverrideFalse(LocalDate deadline) {
        return taskDao.findWithoutReminderConfigDueOn(deadline, LocalDate.now());
    }

    /**
     * Find all tasks with a deadline contained in the list of deadlines, which has notification enabled
     * @param deadlines A list of deadlines
     * @return A list of tasks
     */
    @Transactional
    public List<Task> getTasksWithDeadLineInAndTaskNotificationOverrideFalse(List<LocalDate> deadlines) {
        return taskDao.findWithoutReminderConfigDueOnAnyOf(deadlines, LocalDate.now());
    }

    public List<Task> findAllYearWheelTasksWithDeadlineAfter(final LocalDate date) {
        return taskDao.findTaskForYearWheel(date);
    }

	public Page<Task> getPagedNonDeleted(final TaskType taskType, final int pageSize, final int page) {
		final Pageable pageable = PageRequest.of(page, pageSize, Sort.by("id"));
		if (taskType == null) {
			return taskDao.findNonDeleted(pageable);
		}
		return taskDao.findNonDeletedByTaskType(taskType, pageable);
	}

    /**
     * If this task has an associated inspection asset it, find it
     */
    public Optional<Relatable> findOversightAsset(final Task task) {
        final Long assetId = task.getProperties().stream()
            .filter(p -> ASSOCIATED_INSPECTION_PROPERTY.equals(p.getKey()))
            .map(p -> Long.parseLong(p.getValue()))
            .findFirst().orElse(null);
        if (assetId == null) {
            return Optional.empty();
        }
        return Optional.of(relatableService.findById(assetId)
            .orElseThrow(() -> new RuntimeException("Asset not found")));
    }

    public Task copyTask(final Task oldTask) {
        final Task task = new Task();
        task.setName(oldTask.getName());
        task.setTaskType(oldTask.getTaskType());
        task.setNextDeadline(oldTask.getNextDeadline());
        task.setStartDate(oldTask.getStartDate());
        if (defaultStartDateAndCheckAfterDeadline(task)) {
            throw new IllegalArgumentException("Startdato kan ikke være efter deadline");
        }
        task.setResponsibleUsers(oldTask.getResponsibleUsers());
        task.setResponsibleOu(oldTask.getResponsibleOu());
        task.setRepetition(oldTask.getRepetition());
        task.setTags(oldTask.getTags());
        task.setDescription(oldTask.getDescription());
        task.setCreatedAt(LocalDateTime.now());
        task.setCreatedBy(SecurityUtil.getLoggedInUserUuid());
        task.setIncludeInReport(oldTask.getIncludeInReport());
		task.getNotificationReminders().addAll(oldTask.getNotificationReminders());

        return taskDao.save(task);
    }

    @Transactional
    public Task saveTask(final Task task) {
        if (task.getTaskType() == TaskType.CHECK) {
            findLinkedDocument(task)
                .ifPresent(d -> {
                    // Deadline was changed on the task, reflect this on the document next revision
                    if (d.getNextRevision() == null || !d.getNextRevision().isEqual(task.getNextDeadline())) {
                        d.setNextRevision(task.getNextDeadline());
                    }
					d.setIncludeInYearWheel(task.getIncludeInReport());
				});
            syncLinkedRevisionDates(task, task.getNextDeadline());
        }
        return taskDao.save(task);
    }

	/**
	 * Creates a task or a control the way the user interface and the API both do it.
	 */
	@Transactional
	public Task createTask(final TaskType taskType, final TaskInput input) {
		final Task task = new Task();
		task.setTaskType(taskType);
		apply(task, input);
		return saveTask(task);
	}

	/**
	 * Updates a task or a control the way the user interface and the API both do it. Everything in the input replaces
	 * what the task has. A completed one-off task cannot be updated.
	 */
	@Transactional
	public void updateTask(final Task task, final TaskInput input) {
		if (isCompleted(task)) {
			throw new TaskUpdateException(TaskUpdateException.Reason.ALREADY_COMPLETED);
		}
		apply(task, input);
		saveTask(task);
	}

	private void apply(final Task task, final TaskInput input) {
		if (input.name() != null) {
			task.setName(input.name());
		}
		task.setResponsibleUsers(input.responsibleUsers() == null ? new HashSet<>() : new HashSet<>(input.responsibleUsers()));
		task.setResponsibleOu(input.responsibleOu());
		task.setDepartment(input.department());
		task.setStartDate(input.startDate());
		task.setNextDeadline(input.nextDeadline());
		if (defaultStartDateAndCheckAfterDeadline(task)) {
			throw new TaskUpdateException(TaskUpdateException.Reason.START_DATE_AFTER_DEADLINE);
		}
		if (task.getTaskType() == TaskType.CHECK) {
			task.setRepetition(input.repetition());
		}

		task.setTaskDescriptionTemplate(input.descriptionTemplate());
		// A chosen template locks the description, so the task's own text is only changed when there is no template
		if (input.descriptionTemplate() == null) {
			task.setDescription(input.description());
		}

		task.setNotifyResponsible(input.notifyResponsible());
		task.setIncludeInReport(input.includeInReport());
		final boolean inProgress = Boolean.TRUE.equals(input.inProgress());
		task.setInProgress(inProgress);
		task.setNote(inProgress ? input.note() : null);

		task.getNotificationReminders().clear();
		if (input.notificationReminders() != null) {
			task.getNotificationReminders().addAll(input.notificationReminders());
		}
		replaceLinks(task, input.links());
		task.getSubTasks().clear();
		if (input.subTasks() != null) {
			input.subTasks().stream()
					.filter(subTask -> StringUtils.hasText(subTask.name()))
					.forEach(subTask -> task.getSubTasks().add(new SubTask(null, subTask.name(), subTask.completed(), task)));
		}

		if (input.tags() != null) {
			task.getTags().clear();
			task.getTags().addAll(input.tags());
		}
	}

	// A link that was generated from a document stays marked as generated when it is sent again
	private void replaceLinks(final Task task, final List<TaskInput.LinkInput> links) {
		final Set<String> documentGeneratedUrls = task.getLinks().stream()
				.filter(TaskLink::isDocumentGenerated)
				.map(l -> withScheme(l.getUrl()))
				.collect(Collectors.toSet());
		task.getLinks().clear();
		if (links != null) {
			links.stream()
					.filter(link -> StringUtils.hasText(link.url()))
					.forEach(link -> {
						final String url = withScheme(link.url());
						task.getLinks().add(new TaskLink(null, url, link.name(), documentGeneratedUrls.contains(url), task));
					});
		}
	}

	/**
	 * A one-off task is completed when it has been logged, and it can only be completed once. A control is never
	 * completed, since it starts over.
	 */
	public boolean isCompleted(final Task task) {
		return task.getTaskType() == TaskType.TASK && !task.getLogs().isEmpty();
	}

	/**
	 * Completes a task or a control on behalf of a user, the way the user interface and the API both do it. The completion
	 * is logged, the sub tasks are marked, and a control gets its next deadline.
	 */
	public void completeTask(final Task task, final TaskCompletion completion) {
		if (isCompleted(task)) {
			throw new TaskCompletionException(TaskCompletionException.Reason.ALREADY_COMPLETED);
		}
		final boolean noErrorFound = completion.result() != null
				&& CHOICE_LIST_TASK_RESULT_NO_ERROR_ID.equals(completion.result().getIdentifier());
		if (!StringUtils.hasText(completion.comment()) && !noErrorFound) {
			throw new TaskCompletionException(TaskCompletionException.Reason.COMMENT_REQUIRED);
		}

		final User user = completion.completedBy();
		final TaskLog taskLog = new TaskLog();
		taskLog.setName(task.getName());
		taskLog.setCompleted(completion.dateOfCompletion() == null ? LocalDate.now() : completion.dateOfCompletion());
		taskLog.setDeadline(task.getNextDeadline());
		taskLog.setTask(task);
		taskLog.setCurrentDescription(task.getDescription());
		taskLog.setComment(completion.comment());
		taskLog.setResponsibleOUName(task.getResponsibleOu() == null ? null : task.getResponsibleOu().getName());
		taskLog.setResponsibleUserName(user.getName());
		taskLog.setResponsibleUserUserId(user.getUserId());
		taskLog.setTaskResult(completion.result());
		if (StringUtils.hasText(completion.documentLink())) {
			taskLog.setDocumentationLink(completion.documentLink());
		}
		taskLog.setDocument(completion.document());
		markSubTasks(task, completion.completedSubTaskIds());
		completeTask(task, taskLog, completion.nextDeadline());
	}

	// The sub tasks of a control start over each time, and the ones of a one-off task are marked as stated
	private void markSubTasks(final Task task, final Collection<Long> completedIds) {
		if (task.getSubTasks() == null || task.getSubTasks().isEmpty()) {
			return;
		}
		final boolean control = task.getTaskType() == TaskType.CHECK;
		final Set<Long> completed = control || completedIds == null ? Set.of() : new HashSet<>(completedIds);
		task.getSubTasks().forEach(subTask -> subTask.setCompleted(!control && completed.contains(subTask.getId())));
	}

    @Transactional
    public void completeTask(final Task task, final TaskLog taskLog, final LocalDate overrideNextDeadline) {
        task.getLogs().add(taskLog);
        task.setInProgress(false);
        task.setNote(null);
        if (task.getTaskType() == TaskType.CHECK) {
            final LocalDate nextDeadline = overrideNextDeadline != null
                ? overrideNextDeadline
                : getNextDeadline(task.getNextDeadline(), taskLog.getCompleted(), task.getRepetition());
            // Check if we need to move date on related assets
            findLinkedDocument(task)
                .ifPresent(d -> {
                    if (d.getNextRevision() == null || d.getNextRevision().isEqual(task.getNextDeadline())) {
                        d.setNextRevision(nextDeadline);
                    }
                });
            syncLinkedRevisionDates(task, nextDeadline);
            task.setStartDate(shiftStartDate(task, nextDeadline));
            task.setNextDeadline(nextDeadline);
        }
    }

    /** The start date keeps its distance to the deadline, but never reaches back past the period the new deadline closes. */
    private LocalDate shiftStartDate(final Task task, final LocalDate nextDeadline) {
        final LocalDate startDate = task.getStartDate();
        final LocalDate deadline = task.getNextDeadline();
        if (startDate == null || deadline == null || nextDeadline == null || nextDeadline.equals(deadline)
                || task.getRepetition() == null || task.getRepetition() == TaskRepetition.NONE) {
            return startDate;
        }
        final LocalDate shifted = startDate.plus(Period.between(deadline, nextDeadline));
        final LocalDate periodStart = addInterval(nextDeadline, task.getRepetition(), -1);
        if (shifted.isBefore(periodStart)) {
            return periodStart;
        }
        return shifted.isAfter(nextDeadline) ? nextDeadline : shifted;
    }

    public LocalDate previewNextDeadline(final Task task, final LocalDate completed) {
        return getNextDeadline(task.getNextDeadline(), completed, task.getRepetition());
    }

    public boolean isTaskDone(final Task task) {
		boolean emptyLog = task.getLogs().isEmpty();
        if (emptyLog) {
            return false;
        }
		// OneShot tasks and checks are completed if logs exists
		return task.getTaskType() == TaskType.TASK
				|| (task.getTaskType() == TaskType.CHECK && (task.getRepetition() == null || task.getRepetition().equals(TaskRepetition.NONE)));
    }

    public List<TaskDTO> buildRelatedTasks(final List<ThreatAssessment> threatAssessments, final boolean onlyNotCompleted) {
        return threatAssessments.stream()
            .flatMap(a -> buildRelatedTasks(a, onlyNotCompleted).stream())
            .collect(Collectors.toList());
    }

    public List<TaskDTO> buildRelatedTasks(final ThreatAssessment threatAssessment, final boolean onlyNotCompleted) {
        final List<TaskDTO> relatedTasks = new ArrayList<>();
        final List<Relatable> tasks = relationService.findAllRelatedTo(threatAssessment).stream().filter(r -> r.getRelationType() == RelationType.TASK).toList();
        for (final Relatable taskAsRelatable : tasks) {
            final Task task = (Task) taskAsRelatable;
            if (onlyNotCompleted && !isTaskDone(task)) {
                continue;
            }
            relatedTasks.add(new TaskDTO(task.getId(), task.getName(), task.getTaskType(), task.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", ")), task.getNextDeadline().format(DK_DATE_FORMATTER), task.getNextDeadline().isBefore(LocalDate.now()), findHtmlStatusBadgeForTask(task)));
        }
        return relatedTasks;
    }

    public List<TaskDTO> buildDPIARelatedTasks(final long dpiaId, final boolean onlyNotCompleted) {
        final List<TaskDTO> relatedTasks = new ArrayList<>();
        final List<Task> tasks = findTaskWithProperty(ASSOCIATED_ASSET_DPIA_PROPERTY, "" + dpiaId);
        for (final Task task : tasks) {
            if (onlyNotCompleted && !isTaskDone(task)) {
                continue;
            }
            relatedTasks.add(new TaskDTO(task.getId(), task.getName(), task.getTaskType(), task.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", ")), task.getNextDeadline().format(DK_DATE_FORMATTER), task.getNextDeadline().isBefore(LocalDate.now()), findHtmlStatusBadgeForTask(task)));
        }
        return relatedTasks;
    }

    public String findHtmlStatusBadgeForTask(Task task) {
        if (isTaskDone(task)) {
            return "<div class=\"d-block badge bg-success\">Udført</div>";
        } else if (task.getInProgress()) {
            return "<div class=\"d-block badge bg-lightblue\">I gang</div>";
        } else {
            LocalDate deadline = task.getNextDeadline();
            LocalDate today = LocalDate.now();
            long diff = ChronoUnit.DAYS.between(today, deadline);

            Optional<TaskLog> newestLogOptional = task.getLogs().stream().max((item1, item2) -> Long.compare(item1.getId(), item2.getId()));
            TaskLog newestLog = null;
            if (newestLogOptional.isPresent()) {
                newestLog = newestLogOptional.get();
            }

            String statusText = "Ikke udført";
            if (newestLog != null && newestLog.getTaskResult() != null) {
                statusText = HtmlUtils.htmlEscape(newestLog.getTaskResult().getCaption());
            }

            if (diff < 0) {
                return "<div class=\"d-block badge bg-danger\">" + statusText + "</div>";
            } else if (diff < 31 && diff >= 0) {
                return "<div class=\"d-block badge bg-warning\">" + statusText + "</div>";
            } else {
                return "<div class=\"d-block badge bg-gray-800\">" + statusText + "</div>";
            }

        }
    }


	public StatusCombination calculateStatus(final Task task) {
		if (isTaskDone(task)) {
			return new StatusCombination("Udført", StatusColor.GREEN);
		} else if (task.getInProgress()) {
			return new StatusCombination("I gang", StatusColor.LIGHT_BLUE);
		} else {
			LocalDate deadline = task.getNextDeadline();
			LocalDate today = LocalDate.now();
			long diff = ChronoUnit.DAYS.between(today, deadline);

			Optional<TaskLog> newestLogOptional = task.getLogs().stream().max(Comparator.comparingLong(Relatable::getId));
			TaskLog newestLog = null;
			if (newestLogOptional.isPresent()) {
				newestLog = newestLogOptional.get();
			}

			String statusText = "Ikke udført";
			if (newestLog != null && newestLog.getTaskResult() != null) {
				statusText = newestLog.getTaskResult().getCaption();
			}

			if (diff < 0) {
				return new StatusCombination(statusText, StatusColor.RED);
			} else if (diff < 31 && diff >= 0) {
				return new StatusCombination(statusText, StatusColor.YELLOW);
			} else {
				return new StatusCombination(statusText, StatusColor.GREY);
			}

		}
	}


    @Transactional
    public void deleteAll(final List<Task> tasks) {
        taskDao.deleteAll(tasks);
    }

    @Transactional
    public void deleteById(final Long taskId) {
		relationService.deleteRelatedTo(taskId);
        taskDao.deleteById(taskId);
    }

    public List<TaskLog> logsBetween(final Task task, final LocalDate from, final LocalDate to) {
        return taskLogDao.findAllByTaskFiltered(task, from, to);
    }

    /** A risk assessment's or DPIA's revision check is the source of its next revision date. */
    private void syncLinkedRevisionDates(final Task task, final LocalDate nextDeadline) {
        findLinkedId(task, ASSOCIATED_THREAT_ASSESSMENT_PROPERTY)
            .flatMap(threatAssessmentDao::findById)
            .ifPresent(assessment -> assessment.setNextRevision(nextDeadline));
        findLinkedId(task, ASSOCIATED_ASSET_DPIA_PROPERTY)
            .flatMap(dpiaDao::findById)
            .ifPresent(dpia -> dpia.setNextRevision(nextDeadline));
    }

    private Optional<Long> findLinkedId(final Task task, final String propertyKey) {
        return task.getProperties().stream()
            .filter(p -> p.getKey().equals(propertyKey))
            .findFirst()
            .map(property -> Long.parseLong(property.getValue()));
    }

    private Optional<Document> findLinkedDocument(final Task task) {
        return task.getProperties().stream()
            .filter(p -> p.getKey().equals(ASSOCIATED_DOCUMENT_PROPERTY))
            .findFirst()
            .flatMap(property ->
                documentDao.findById(Long.parseLong(property.getValue())));
    }

    private LocalDate getNextDeadline(final LocalDate deadline, final LocalDate completed, final TaskRepetition repetition) {
        if (repetition == null || repetition == TaskRepetition.NONE || deadline == null) {
            return deadline;
        }
        final LocalDate effectiveCompleted = completed != null ? completed : LocalDate.now();
        if (isBeforeCurrentPeriodStart(effectiveCompleted, deadline, repetition)) {
            return deadline;
        }
        long intervals = 0;
        LocalDate next;
        do {
            intervals++;
            next = addInterval(deadline, repetition, intervals);
        } while (!next.isAfter(effectiveCompleted));
        return next;
    }

    private boolean isBeforeCurrentPeriodStart(final LocalDate completed, final LocalDate deadline, final TaskRepetition repetition) {
        final LocalDate periodStart = addInterval(deadline, repetition, -1);
        return !completed.isAfter(periodStart);
    }

    private LocalDate addInterval(final LocalDate date, final TaskRepetition repetition, final long multiplier) {
        return switch (repetition) {
			case WEEKLY -> date.plusWeeks(multiplier);
			case EVERY_2_MONTHS -> date.plusMonths(2L * multiplier);
			case EVERY_3_MONTHS -> date.plusMonths(3L * multiplier);
			case EVERY_4_MONTHS -> date.plusMonths(4L * multiplier);
            case MONTHLY -> date.plusMonths(multiplier);
            case QUARTERLY -> date.plusMonths(3L * multiplier);
            case HALF_YEARLY -> date.plusMonths(6L * multiplier);
            case YEARLY -> date.plusYears(multiplier);
            case EVERY_SECOND_YEAR -> date.plusYears(2L * multiplier);
            case EVERY_THIRD_YEAR -> date.plusYears(3L * multiplier);
            case EVERY_FOURTH_YEAR -> date.plusYears(4L * multiplier);
            case NONE -> throw new IllegalStateException("addInterval called with NONE repetition");
            default -> throw new IllegalStateException("addInterval called with unsupported repetition: " + repetition);
        };
    }

    /**
     * Gets all TaskLogs belonging to the given tasks
     * @param taskList
     * @return
     */
    public List<TaskLog> getLogsForTasks (final List<Task> taskList) {
        return taskLogDao.findByTaskIdIn(taskList.stream().map(Relatable::getId).toList());
    }

	/** The deadlines each task's completions were logged against, keyed by task id. */
	public Map<Long, Set<LocalDate>> getLoggedDeadlines(final Collection<Long> taskIds) {
		if (taskIds.isEmpty()) {
			return Map.of();
		}
		return taskLogDao.findLoggedDeadlinesByTaskIdIn(taskIds).stream()
				.collect(Collectors.groupingBy(TaskLogDeadlineDTO::taskId,
						Collectors.mapping(TaskLogDeadlineDTO::deadline, Collectors.toSet())));
	}

	public Set<Task> findAllUnrelatedTasksForResponsibleUser (User user) {
		return taskDao.findAllByResponsibleUserAndNotRelatedToAnyAsset(user);
	}

	public Page<TaskGrid> getTasks(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		return getTasks(sortColumn, sortDirection, filters, page, pageLimit, user, false);
	}

	public Page<TaskGrid> getTasks(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user, boolean onlyMine) {
		Page<TaskGrid> tasks;
		filters = new HashMap<>(filters);
		final List<QueryPredicateBuilder<TaskGrid>> queryPredicates = List.of(extractDateWithinPredicate(filters));
		filters.keySet().removeAll(DATE_WITHIN_FILTER_KEYS);

		// if onlyMine is true - only show the tasks assigned to the user, even if read_all
		if (!onlyMine && SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			// Logged-in user can see all
			tasks = taskGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, TaskGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					TaskGrid.class,
					queryPredicates
			);
		}
		else {
			// Logged-in user can see only own
			tasks = taskGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, TaskGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					TaskGrid.class,
					queryPredicates
			);
		}
		return tasks;
	}

	@Transactional(readOnly = true)
	public Page<TaskGrid> getTasksForUser(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		filters = new HashMap<>(filters);
		final List<QueryPredicateBuilder<TaskGrid>> queryPredicates = List.of(extractDateWithinPredicate(filters));
		filters.keySet().removeAll(DATE_WITHIN_FILTER_KEYS);
		return taskGridDao.findAllWithAssignedUser(
				validateSearchFilters(filters, TaskGrid.class),
				user,
				buildPageable(page, pageLimit, sortColumn, sortDirection),
				TaskGrid.class,
				queryPredicates
		);
	}

	private static final Set<String> DATE_WITHIN_FILTER_KEYS = Set.of("dateField", "fromDate", "toDate");

	private static QueryPredicateBuilder<TaskGrid> extractDateWithinPredicate(final Map<String, String> filters) {
		final TaskDateFilter dateFilter = TaskDateFilter.parse(filters.get("dateField"));
		final LocalDate from = parseDate(filters.get("fromDate"));
		final LocalDate to = parseDate(filters.get("toDate"));
		return TaskPredicates.dateWithin(dateFilter, from, to);
	}

	private static LocalDate parseDate(final String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		try {
			return LocalDate.parse(value, DK_DATE_FORMATTER);
		} catch (final DateTimeParseException e) {
			return null;
		}
	}

	public List<Task> getByIds (List<Long> ids) {
		return taskDao.findAllById(ids);
	}

	public List<TaskDao.DocumentCheck> findDocumentChecks(final Collection<String> documentIds) {
		return documentIds.isEmpty() ? List.of() : taskDao.findDocumentChecks(documentIds);
	}

	public boolean isInUseOnTaskLog(Long existingId) {
		return taskLogDao.existsByTaskResultId(existingId);
	}

	@Override
	@Transactional
	public Tag addTag(Long entityId, Tag tag) {
		Task entity = taskDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Task.class.getSimpleName() + " not found with id: " + entityId));

		entity.getTags().add(tag);
		taskDao.save(entity);

		return tag;
	}

	@Override
	@Transactional
	public Tag removeTag(Long entityId, Long tagId) {
		Task entity = taskDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Task.class.getSimpleName() + " not found with id: " + entityId));

		Set<Tag> tags = entity.getTags();
		Tag tag = tags.stream().filter(t -> t.getId() == tagId).findAny().orElse(null);
		if (tag != null) {
			entity.getTags().remove(tag);
			taskDao.save(entity);
		}
		return tag;
	}

	@Override
	public Class<Task> getEntityType() {
		return Task.class;
	}

	@Override
	public Set<Tag> findTagsByEntityId(Long entityId) {
		return taskDao.findTagsByEntityId(entityId);
	}

	@Override
	public Set<Tag> findTagsByEntityIds(Collection<Long> entityIds) {
		return taskDao.findTagsByEntityIds(entityIds);
	}

	public List<Task> getTasksWithDeadlineAtAndNotificationSettingContains(LocalDate deadline, NotificationSetting setting) {
		return taskDao.findWithReminderConfigDueOn(deadline, LocalDate.now())
				.stream()
				.filter(task -> task.getNotificationReminders().contains(setting))
				.collect(Collectors.toList());
	}

	public List<Task> getTasksWithDeadlineInAndNotificationSettingContains(List<LocalDate> deadlines, NotificationSetting setting) {
		return taskDao.findWithReminderConfigDueOnAnyOf(deadlines, LocalDate.now())
				.stream()
				.filter(task -> task.getNotificationReminders().contains(setting))
				.collect(Collectors.toList());
	}

	public void addRelations(final Task savedTask, final List<Relatable> relatables) {
		for (final Relatable relatable : relatables) {
			relationService.addRelation(savedTask, relatable);
		}
	}

	public List<Task> findByIds(List<Long> ids, User user) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		// Fetch all tasks by IDs
		List<Task> tasks = taskDao.findAllById(ids);

		// Apply security filtering
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return tasks;
		} else {
			// User can only read tasks where they are one of the responsible users
			return tasks.stream()
					.filter(task -> task.getResponsibleUsers().stream()
							.anyMatch(responsibleUser -> responsibleUser.getUuid().equals(user.getUuid())))
					.toList();
		}
	}

	public List<TaskListDTO> convertRelatableToTaskListDTO(final List<Relatable> relatable) {
		// We need the taskIds to fetch Task with the responsible relations (A little inefficient, but best case without refactoring relationService)
		final List<Long> taskIds = relatable.stream()
				.filter(r -> r.getRelationType() == RelationType.TASK)
				.map(Relatable::getId)
				.toList();
		// Fetch responsibleUser and responsibleOu in the same call to avoid N+1 queries
		final Map<Long, Task> tasksById = taskDao.findAllByIdInWithResponsible(taskIds).stream()
				.collect(Collectors.toMap(Task::getId, t -> t));

		return taskIds.stream()
				.map(id -> {
					Task task = tasksById.get(id);
					if (task == null) {
						return null;
					}
					return new TaskListDTO(
							task.getId(),
							task.getName(),
							task.getResponsibleUsers().stream()
									.map(User::getName)
									.collect(Collectors.joining(", ")),
							task.getResponsibleOu() != null ? task.getResponsibleOu().getName() : "",
							task.getTaskType().getMessage(),
							task.getNextDeadline().toString(),
							task.getRepetition() != null ? task.getRepetition().getMessage() : "",
							findHtmlStatusBadgeForTask(task),
							RelationType.TASK
					);
				})
				.filter(Objects::nonNull)
				.toList();
	}
}
