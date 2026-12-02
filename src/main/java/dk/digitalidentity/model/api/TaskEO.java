package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DESCRIPTION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_NAME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_NOTE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_REPETITION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_STATUS_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_TYPE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Task")
public class TaskEO {
	public enum TaskType {
		TASK, CHECK
	}
	public enum Repetition {
		NONE, WEEKLY, MONTHLY, QUARTERLY, EVERY_2_MONTHS, EVERY_3_MONTHS, EVERY_4_MONTHS, HALF_YEARLY, YEARLY, EVERY_SECOND_YEAR, EVERY_THIRD_YEAR, EVERY_FOURTH_YEAR
	}
	public enum NotificationSetting {
		ONEMONTHBEFORE, SEVENDAYSBEFORE, ONEDAYBEFORE, ONDAY, EVERYSEVENDAYSAFTER
	}
	public enum Status {
		FUTURE, EXCEEDED, IN_PROGRESS, COMPLETED
	}

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE)
	private Integer version;
	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "Name of the task", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_NAME_EXAMPLE)
	private String name;
	@Schema(description = "TASK is a one-off task, CHECK is a control that can repeat", example = TASK_TYPE_EXAMPLE)
	private TaskType taskType;
	@Schema(description = "Task description. If a description template is chosen, this is the text of the template", example = TASK_DESCRIPTION_EXAMPLE)
	private String description;
	@Schema(description = "Chosen description template, if any")
	private TaskDescriptionTemplateEO descriptionTemplate;
	@Schema(description = "Deadline status of the task", accessMode = Schema.AccessMode.READ_ONLY, example = TASK_STATUS_EXAMPLE)
	private Status status;
	@Schema(description = "Responsible users")
	private List<UserEO> responsibleUsers;
	@Schema(description = "Responsible organisation unit")
	private OrganisationUnitEO responsibleOu;
	@Schema(description = "Department")
	private OrganisationUnitEO department;
	@Schema(description = "Start date of the task", example = TASK_DATE_EXAMPLE)
	private LocalDate startDate;
	@Schema(description = "Next deadline of the task", example = TASK_DATE_EXAMPLE)
	private LocalDate nextDeadline;
	@Schema(description = "Repetition, only used by controls", example = TASK_REPETITION_EXAMPLE)
	private Repetition repetition;
	@Schema(description = "Whether the responsible users are notified")
	private Boolean notifyResponsible;
	@Schema(description = "When reminders are sent before and after the deadline")
	private Set<NotificationSetting> notificationReminders;
	@Schema(description = "Whether the task is included in the year wheel and reports")
	private Boolean includeInReport;
	@Schema(description = "Whether the task is in progress")
	private Boolean inProgress;
	@Schema(description = "Note on the progress, only kept while the task is in progress", example = TASK_NOTE_EXAMPLE)
	private String note;
	@Schema(description = "Links")
	private List<TaskLinkEO> links;
	@Schema(description = "Sub tasks")
	private List<SubTaskEO> subTasks;
	@Schema(description = "Tags")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the task, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
