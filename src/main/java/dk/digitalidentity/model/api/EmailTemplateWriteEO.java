package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "EmailTemplateWrite")
public class EmailTemplateWriteEO {
	@NotBlank
	@Schema(description = "The subject of the mail", requiredMode = Schema.RequiredMode.REQUIRED)
	private String title;
	@NotBlank
	@Schema(description = "The text of the mail as HTML", requiredMode = Schema.RequiredMode.REQUIRED)
	private String message;
	@NotNull
	@Schema(description = "Whether the mail is sent", requiredMode = Schema.RequiredMode.REQUIRED)
	private Boolean enabled;
}
