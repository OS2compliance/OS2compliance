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
@Schema(name = "RiskAssessment", description = "A risk assessment. The threats and their answers are a separate resource under /risk-assessments/{id}/threats")
public class RiskAssessmentEO {
	public enum Type {
		ASSET, REGISTER, SCENARIO, SUPPLIER
	}
	public enum Assessment {
		RED, ORANGE, GREEN, LIGHT_GREEN, YELLOW
	}
	public enum RevisionInterval {
		NONE, MONTHLY, EVERY_2_MONTHS, EVERY_3_MONTHS, QUARTERLY, EVERY_4_MONTHS, HALF_YEARLY, YEARLY, EVERY_SECOND_YEAR, EVERY_THIRD_YEAR, EVERY_FOURTH_YEAR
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
	@Schema(description = "Name of the risk assessment")
	private String name;
	@Schema(description = "What the assessment is about. Decides whether it has assets, a register or a supplier. Cannot be changed")
	private Type type;
	@Schema(description = "True for a risk assessment that only links to an analysis made elsewhere. These have no threat catalogs and no threats", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean fromExternalSource;
	@Schema(description = "Link to the external analysis, only used by external risk assessments")
	private String externalLink;
	@Schema(description = "Responsible user")
	private UserEO responsibleUser;
	@Schema(description = "Responsible organisation unit")
	private OrganisationUnitEO responsibleOu;
	@Schema(description = "The users who were present at the meeting")
	private List<UserEO> presentAtMeeting;
	@Schema(description = "The selected threat catalogs. The threats of the catalogs are what is assessed")
	private List<ThreatCatalogReferenceEO> threatCatalogs;
	@Schema(description = "The assets, for a risk assessment of type ASSET")
	private List<AssetReferenceEO> assets;
	@Schema(description = "The register, for a risk assessment of type REGISTER")
	private EntityReferenceEO register;
	@Schema(description = "The supplier, for a risk assessment of type SUPPLIER")
	private EntityReferenceEO supplier;
	@Schema(description = "Whether the consequences for the registered persons are assessed. Set when creating and cannot be changed")
	private boolean registered;
	@Schema(description = "Whether the consequences for the organisation are assessed. Set when creating and cannot be changed")
	private boolean organisation;
	@Schema(description = "Whether the consequences for society are assessed. Set when creating and cannot be changed")
	private boolean society;
	@Schema(description = "Whether authenticity is assessed for society. Set when creating and cannot be changed")
	private boolean authenticity;
	@Schema(description = "Whether the consequences were inherited from the assets. Set when creating and cannot be changed")
	private boolean inherit;
	@Schema(description = "Comment")
	private String comment;
	@Schema(description = "The overall assessment, calculated from the highest risk of the threats. Cannot be set", accessMode = Schema.AccessMode.READ_ONLY)
	private Assessment assessment;
	@Schema(description = "Date of the next revision. Set through the associated control, so it cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY, example = TASK_DATE_EXAMPLE)
	private LocalDate nextRevision;
	@Schema(description = "How often the assessment is revised. Set through the associated control, so it cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY)
	private RevisionInterval revisionInterval;
	@Schema(description = "Whether the risk assessment has been opted out. Cannot be changed here", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean hidden;
	@Schema(description = "Tags")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the risk assessment, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
