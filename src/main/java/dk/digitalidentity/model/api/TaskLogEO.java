package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TaskLog", description = "A completion of a task or a control")
public class TaskLogEO {
	@Schema(description = "Internal ID in OS2compliance")
	private Long id;
	@Schema(description = "Name of the task when it was completed")
	private String name;
	@Schema(description = "The description of the task when it was completed")
	private String description;
	@Schema(description = "The date it was completed", example = TASK_DATE_EXAMPLE)
	private LocalDate completed;
	@Schema(description = "The deadline it was completed for", example = TASK_DATE_EXAMPLE)
	private LocalDate deadline;
	@Schema(description = "What was done")
	private String comment;
	@Schema(description = "The result of a control")
	private ChoiceValueEO result;
	@Schema(description = "A link to the documentation")
	private String documentationLink;
	@Schema(description = "The ID of the document that documents the completion")
	private Long documentId;
	@Schema(description = "Name of the user who completed it")
	private String completedByName;
	@Schema(description = "User ID of the user who completed it")
	private String completedByUserId;
	@Schema(description = "Name of the organisation unit that was responsible")
	private String responsibleOuName;
}
