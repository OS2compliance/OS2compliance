package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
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
@Schema(name = "RiskThreatPrecautions")
public class RiskThreatPrecautionsEO {
	@Schema(description = "Identifies a threat from one of the selected catalogs. Send this or customThreatId")
	private String catalogThreatIdentifier;
	@Schema(description = "Identifies one of the custom threats of the risk assessment. Send this or catalogThreatIdentifier")
	private Long customThreatId;
	@NotNull
	@Schema(description = "The IDs of the precautions the threat has afterwards. An empty list removes them all", requiredMode = Schema.RequiredMode.REQUIRED)
	private List<Long> precautionIds;
}
