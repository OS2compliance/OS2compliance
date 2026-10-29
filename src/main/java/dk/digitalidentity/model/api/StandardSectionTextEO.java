package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "StandardSectionText")
public class StandardSectionTextEO {
	@NotBlank
	@Size(max = 200)
	@Schema(description = "The text of the section in the standard", requiredMode = Schema.RequiredMode.REQUIRED)
	private String text;
}
