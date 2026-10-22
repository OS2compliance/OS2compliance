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
@Schema(name = "CustomThreat", description = "A threat that has been added to a single risk assessment")
public class CustomThreatEO {
	@Schema(description = "Internal ID in OS2compliance, used as customThreatId when answering the threat", accessMode = Schema.AccessMode.READ_ONLY)
	private Long id;
	@Schema(description = "The type of the threat")
	private String threatType;
	@NotBlank
	@Schema(description = "Description of the threat", requiredMode = Schema.RequiredMode.REQUIRED)
	private String description;
}
