package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RiskAssessmentUpdate")
public class RiskAssessmentUpdateEO extends RiskAssessmentCreateEO {
	@NotNull
	@Schema(description = "Resource version, must always match current version when updating", requiredMode = Schema.RequiredMode.REQUIRED, example = VERSION_EXAMPLE)
	private Integer version;
}
