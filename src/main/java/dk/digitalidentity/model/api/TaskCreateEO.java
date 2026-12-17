package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DESCRIPTION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_NAME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_NOTE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_REPETITION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_TYPE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TaskCreate")
public class TaskCreateEO {
	@NotEmpty
	@Schema(description = "Name of the task", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_NAME_EXAMPLE)
	private String name;
	@NotNull
	@Schema(description = "TASK is a one-off task, CHECK is a control that can repeat. Cannot be changed after creation", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_TYPE_EXAMPLE)
	private TaskEO.TaskType taskType;
	@Schema(description = "Task description, ignored when a description template is chosen", example = TASK_DESCRIPTION_EXAMPLE)
	private String description;
	@Valid
	@Schema(description = "Description template, its text replaces the description")
	private TaskDescriptionTemplateEO descriptionTemplate;
	@NotEmpty
	@Valid
	@Schema(description = "Responsible users, at least one is required", requiredMode = Schema.RequiredMode.REQUIRED)
	private List<UserWriteEO> responsibleUsers;
	@Schema(description = "Responsible organisation unit, identified by uuid")
	private OrganisationUnitEO responsibleOu;
	@Schema(description = "Department, identified by uuid")
	private OrganisationUnitEO department;
	@Schema(description = "Start date, defaults to today and cannot be after the deadline", example = TASK_DATE_EXAMPLE)
	private LocalDate startDate;
	@NotNull
	@Schema(description = "Next deadline of the task", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_DATE_EXAMPLE)
	private LocalDate nextDeadline;
	@Schema(description = "Repetition, only used by controls", example = TASK_REPETITION_EXAMPLE)
	private TaskEO.Repetition repetition;
	@Schema(description = "Whether the responsible users are notified, defaults to true")
	private Boolean notifyResponsible;
	@Schema(description = "When reminders are sent before and after the deadline")
	private Set<TaskEO.NotificationSetting> notificationReminders;
	@Schema(description = "Whether the task is included in the year wheel and reports, defaults to false")
	private Boolean includeInReport;
	@Schema(description = "Whether the task is in progress, defaults to false")
	private Boolean inProgress;
	@Schema(description = "Note on the progress, only kept while the task is in progress", example = TASK_NOTE_EXAMPLE)
	private String note;
	@Valid
	@Schema(description = "Links")
	private List<TaskLinkEO> links;
	@Valid
	@Schema(description = "Sub tasks")
	private List<SubTaskEO> subTasks;
	@Valid
	@Schema(description = "Tags, identified by id")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the task, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
