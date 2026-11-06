package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static dk.digitalidentity.model.api.Examples.CHOICE_VALUE_IDENTIFIER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.CHOICE_VALUE_NAME_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ChoiceValueReference")
public class ChoiceValueEO {
	@NotBlank
	@Schema(description = "Human-readable unique identifier for the value", requiredMode = Schema.RequiredMode.REQUIRED, example = CHOICE_VALUE_IDENTIFIER_EXAMPLE)
	private String identifier;
	@Schema(description = "Displayed value", accessMode = Schema.AccessMode.READ_ONLY, example = CHOICE_VALUE_NAME_EXAMPLE)
	private String name;
}
