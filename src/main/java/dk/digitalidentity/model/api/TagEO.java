package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static dk.digitalidentity.model.api.Examples.TAG_ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TAG_VALUE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Tag")
public class TagEO {
	@NotNull
	@Schema(description = "Internal ID of the tag in OS2compliance", requiredMode = Schema.RequiredMode.REQUIRED, example = TAG_ID_EXAMPLE)
	private Long id;
	@Schema(description = "Displayed value of the tag", accessMode = Schema.AccessMode.READ_ONLY, example = TAG_VALUE_EXAMPLE)
	private String value;
}
