package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "PrecautionCreate")
public class PrecautionCreateEO {
	@NotEmpty
	@Schema(description = "Name of the precaution", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "Description of the precaution")
	private String description;
	@Schema(description = "Custom properties that can be set on the precaution, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
