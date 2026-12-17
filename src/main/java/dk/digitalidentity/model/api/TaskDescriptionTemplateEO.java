package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static dk.digitalidentity.model.api.Examples.TASK_TEMPLATE_IDENTIFIER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_TEMPLATE_NAME_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TaskDescriptionTemplate")
public class TaskDescriptionTemplateEO {
	@NotBlank
	@Schema(description = "Human-readable unique identifier for the template", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_TEMPLATE_IDENTIFIER_EXAMPLE)
	private String identifier;
	@Schema(description = "Displayed name of the template", accessMode = Schema.AccessMode.READ_ONLY, example = TASK_TEMPLATE_NAME_EXAMPLE)
	private String name;
}
