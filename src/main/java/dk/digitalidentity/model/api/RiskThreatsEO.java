package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RiskThreats")
public class RiskThreatsEO {
	@Valid
	@Schema(description = "The threats of the selected catalogs followed by the custom threats. When updating, only the threats that are sent are changed, and the answer to each of them is replaced")
	private List<RiskThreatEO> threats;
}
