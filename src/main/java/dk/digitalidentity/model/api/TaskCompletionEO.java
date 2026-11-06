package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TaskCompletion")
public class TaskCompletionEO {
	@NotNull
	@Valid
	@Schema(description = "The user who completed the task, who is written on the log", requiredMode = Schema.RequiredMode.REQUIRED)
	private UserWriteEO completedBy;
	@Schema(description = "What was done. Required unless the result is that no error was found")
	private String comment;
	@Valid
	@Schema(description = "The result of a control, one of the values of the choice list control-result")
	private ChoiceValueEO result;
	@Schema(description = "The date the task was completed. Defaults to today", example = TASK_DATE_EXAMPLE)
	private LocalDate dateOfCompletion;
	@Schema(description = "The next deadline of a control. Defaults to what the repetition of the control gives. Not used by one-off tasks", example = TASK_DATE_EXAMPLE)
	private LocalDate nextDeadline;
	@Schema(description = "A link to the documentation")
	private String documentLink;
	@Schema(description = "The ID of a document that documents the completion")
	private Long documentId;
	@Schema(description = "The IDs of the sub tasks that were completed. Only used by one-off tasks, since the sub tasks of a control start over")
	private List<Long> subTasksCompleted;
}
