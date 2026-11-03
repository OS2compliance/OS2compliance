package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static dk.digitalidentity.model.api.Examples.TASK_LINK_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_LINK_NAME_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TaskLink")
public class TaskLinkEO {
	@NotBlank
	@Schema(description = "Link URL, https:// is added if the scheme is missing", requiredMode = Schema.RequiredMode.REQUIRED, example = TASK_LINK_EXAMPLE)
	private String url;
	@Size(max = 255)
	@Schema(description = "Link text shown instead of the URL", example = TASK_LINK_NAME_EXAMPLE)
	private String name;
	@Schema(description = "Set by OS2compliance for generated links, the flag is kept on update when the same URL is sent again", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean documentGenerated;
}
