package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "RiskThreat", description = "A threat of the risk assessment and the answer given to it. Probability, consequences and residual risk are on the scale of the municipality, normally 1 to 4")
public class RiskThreatEO {
	public enum Method {
		NONE, ACCEPT, AVOID, SHARE, MITIGER
	}

	@Schema(description = "Identifies a threat from one of the selected catalogs. Send this or customThreatId")
	private String catalogThreatIdentifier;
	@Schema(description = "Identifies one of the custom threats of the risk assessment. Send this or catalogThreatIdentifier")
	private Long customThreatId;
	@Schema(description = "Identifier of the catalog of the threat", accessMode = Schema.AccessMode.READ_ONLY)
	private String catalogIdentifier;
	@Schema(description = "The type of the threat", accessMode = Schema.AccessMode.READ_ONLY)
	private String threatType;
	@Schema(description = "Description of the threat", accessMode = Schema.AccessMode.READ_ONLY)
	private String description;
	@Schema(description = "Order of the threat in its catalog", accessMode = Schema.AccessMode.READ_ONLY)
	private Long sortKey;

	@Schema(description = "Whether the threat is not relevant. A threat that is not relevant has no probability and no consequences, so those are ignored")
	private boolean notRelevant;
	@Schema(description = "Probability of the threat")
	private Integer probability;
	@Schema(description = "Consequence for confidentiality for the registered persons. Only if the risk assessment assesses registered")
	private Integer confidentialityRegistered;
	@Schema(description = "Consequence for integrity for the registered persons. Only if the risk assessment assesses registered")
	private Integer integrityRegistered;
	@Schema(description = "Consequence for availability for the registered persons. Only if the risk assessment assesses registered")
	private Integer availabilityRegistered;
	@Schema(description = "Consequence for confidentiality for the organisation. Only if the risk assessment assesses organisation")
	private Integer confidentialityOrganisation;
	@Schema(description = "Consequence for integrity for the organisation. Only if the risk assessment assesses organisation")
	private Integer integrityOrganisation;
	@Schema(description = "Consequence for availability for the organisation. Only if the risk assessment assesses organisation")
	private Integer availabilityOrganisation;
	@Schema(description = "Consequence for confidentiality for society. Only if the risk assessment assesses society")
	private Integer confidentialitySociety;
	@Schema(description = "Consequence for integrity for society. Only if the risk assessment assesses society")
	private Integer integritySociety;
	@Schema(description = "Consequence for availability for society. Only if the risk assessment assesses society")
	private Integer availabilitySociety;
	@Schema(description = "Consequence for authenticity for society. Only if the risk assessment assesses society and authenticity")
	private Integer authenticitySociety;
	@Schema(description = "Description of the problem")
	private String problem;
	@Schema(description = "Additional measures")
	private String additionalMeasures;
	@Schema(description = "How the threat is handled. Defaults to NONE. NONE and ACCEPT have no residual risk, so that is ignored")
	private Method method;
	@Schema(description = "Elaboration on how the threat is handled")
	private String elaboration;
	@Schema(description = "Probability after the measures")
	private Integer residualRiskProbability;
	@Schema(description = "Consequence after the measures")
	private Integer residualRiskConsequence;
	@Schema(description = "IDs of the precautions related to the threat. They are related through OS2compliance and cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY)
	private List<Long> precautionIds;
}
