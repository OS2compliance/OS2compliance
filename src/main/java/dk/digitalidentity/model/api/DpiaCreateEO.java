package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "DpiaCreate")
public class DpiaCreateEO {
	@Schema(description = "Name of the DPIA. Defaults to a name made from the assets when creating, and is kept when left out on update")
	private String name;
	@Schema(description = "Link to an analysis made elsewhere. Sending a link when creating makes the DPIA external, and the type cannot be changed afterwards")
	private String externalLink;
	@Valid
	@Schema(description = "The assets the DPIA is about")
	private List<AssetReferenceEO> assets;
	@Valid
	@Schema(description = "Responsible user")
	private UserWriteEO responsibleUser;
	@Schema(description = "Responsible organisation unit, identified by uuid")
	private OrganisationUnitEO responsibleOu;
	@Schema(description = "The date the information was last updated by a user", example = TASK_DATE_EXAMPLE)
	private LocalDate userUpdatedDate;
	@Schema(description = "Comment")
	private String comment;
	@Schema(description = "The conclusion of the DPIA")
	private String conclusion;
	@Schema(description = "Identifiers of the quality checks that have been made, from the choice list dpia-quality-checklist")
	private List<String> qualityChecks;
	@Schema(description = "IDs of the risk assessments the DPIA has taken into account")
	private List<Long> checkedThreatAssessmentIds;
	@Valid
	@Schema(description = "Tags, identified by id")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the DPIA, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
