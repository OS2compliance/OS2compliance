package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "StandardCreate")
public class StandardCreateEO {
	@NotBlank
	@Pattern(regexp = "[a-zA-Z0-9_.\\-]+", message = "may only contain letters, digits, underscores, dots and dashes")
	@Schema(description = "Identifier of the standard. It cannot be changed afterwards", requiredMode = Schema.RequiredMode.REQUIRED)
	private String identifier;
	@NotBlank
	@Schema(description = "Name of the standard", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
}
