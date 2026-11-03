package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "DpiaTemplateOptOut")
public class DpiaTemplateOptOutEO {
	@NotNull
	@Schema(description = "Whether the organisation has opted out of the section. Only sections that can be opted out of can be set to true", requiredMode = Schema.RequiredMode.REQUIRED)
	private Boolean hasOptedOut;
}
