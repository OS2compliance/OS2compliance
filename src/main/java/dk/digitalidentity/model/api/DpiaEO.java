package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Dpia", description = "A data protection impact assessment (konsekvensanalyse). The sections and the screening are separate resources under /dpias/{id}")
public class DpiaEO {
	public enum RevisionInterval {
		NONE, YEARLY, EVERY_SECOND_YEAR, EVERY_THIRD_YEAR, EVERY_FOURTH_YEAR
	}
	public enum ScreeningConclusion {
		RED, YELLOW, GREEN, GREY
	}

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE)
	private Integer version;
	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "Name of the DPIA")
	private String name;
	@Schema(description = "True for a DPIA that only links to an analysis made elsewhere. These have no sections and no screening", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean fromExternalSource;
	@Schema(description = "Link to the external analysis, only used by external DPIAs")
	private String externalLink;
	@Schema(description = "The assets the DPIA is about")
	private List<AssetReferenceEO> assets;
	@Schema(description = "Responsible user")
	private UserEO responsibleUser;
	@Schema(description = "Responsible organisation unit")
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
	@Schema(description = "Date of the next revision. Set through the associated control, so it cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY, example = TASK_DATE_EXAMPLE)
	private LocalDate nextRevision;
	@Schema(description = "How often the DPIA is revised. Set through the associated control, so it cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY)
	private RevisionInterval revisionInterval;
	@Schema(description = "The conclusion of the screening, calculated from its answers. See /dpias/{id}/screening", accessMode = Schema.AccessMode.READ_ONLY)
	private ScreeningConclusion screeningConclusion;
	@Schema(description = "Tags")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the DPIA, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
