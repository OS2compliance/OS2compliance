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
@Schema(name = "RegisterConsequenceAssessmentColumn", description = "The consequences for one part of the organisation, for fx a department")
public class ConsequenceAssessmentColumnEO {
	@NotBlank
	@Schema(description = "Identifier of the column, from the choice list organisation-assessment-columns", requiredMode = Schema.RequiredMode.REQUIRED)
	private String identifier;
	@Schema(description = "Displayed name of the column", accessMode = Schema.AccessMode.READ_ONLY)
	private String name;
	@Schema(description = "Consequence for availability")
	private Integer availability;
	@Schema(description = "Consequence for integrity")
	private Integer integrity;
	@Schema(description = "Consequence for confidentiality")
	private Integer confidentiality;
}
