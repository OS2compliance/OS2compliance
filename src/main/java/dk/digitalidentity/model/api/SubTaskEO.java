package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "SubTask")
public class SubTaskEO {
	@NotBlank
	@Schema(description = "Name of the sub task", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "Whether the sub task is completed")
	private boolean completed;
}
