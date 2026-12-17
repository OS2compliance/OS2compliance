package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RegisterConsequenceAssessment", description = "The consequences of the register being compromised. Values are on the scale of the municipality, normally 1 to 4")
public class ConsequenceAssessmentEO {
	public enum Assessment {
		RED, ORANGE, GREEN, LIGHT_GREEN, YELLOW
	}

	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "The overall assessment, calculated from the highest value below. Cannot be set", accessMode = Schema.AccessMode.READ_ONLY)
	private Assessment assessment;

	@Schema(description = "Consequence for confidentiality for the registered persons")
	private Integer confidentialityRegistered;
	@Schema(description = "Consequence for integrity for the registered persons")
	private Integer integrityRegistered;
	@Schema(description = "Consequence for availability for the registered persons")
	private Integer availabilityRegistered;
	@Schema(description = "Reason for the assessment of the registered persons")
	private String registeredReason;

	@Schema(description = "Consequence for confidentiality for the organisation. Calculated from the columns when there are any, and then ignored when sent")
	private Integer confidentialityOrganisation;
	@Schema(description = "Consequence for integrity for the organisation. Calculated from the columns when there are any, and then ignored when sent")
	private Integer integrityOrganisation;
	@Schema(description = "Consequence for availability for the organisation. Calculated from the columns when there are any, and then ignored when sent")
	private Integer availabilityOrganisation;
	@Schema(description = "Reason for the assessment of the organisation")
	private String organisationReason;
	@Valid
	@Schema(description = "Consequences per part of the organisation. When there are columns, the highest value of each type becomes the value for the organisation")
	private List<ConsequenceAssessmentColumnEO> organisationColumns;

	@Schema(description = "Consequence for confidentiality for society")
	private Integer confidentialitySociety;
	@Schema(description = "Consequence for integrity for society")
	private Integer integritySociety;
	@Schema(description = "Consequence for availability for society")
	private Integer availabilitySociety;
	@Schema(description = "Consequence for authenticity for society")
	private Integer authenticitySociety;
	@Schema(description = "Reason for the assessment of society")
	private String societyReason;
}
