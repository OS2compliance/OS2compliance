package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RiskAssessmentCreate")
public class RiskAssessmentCreateEO {
	@NotEmpty
	@Schema(description = "Name of the risk assessment", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@NotNull
	@Schema(description = "What the assessment is about. ASSET needs assets, REGISTER needs a register, SUPPLIER needs a supplier and SCENARIO has none. Cannot be changed afterwards", requiredMode = Schema.RequiredMode.REQUIRED)
	private RiskAssessmentEO.Type type;
	@Schema(description = "Link to an analysis made elsewhere. Sending a link when creating makes the risk assessment external, and that cannot be changed afterwards")
	private String externalLink;
	@Valid
	@Schema(description = "Responsible user")
	private UserWriteEO responsibleUser;
	@Schema(description = "Responsible organisation unit, identified by uuid")
	private OrganisationUnitEO responsibleOu;
	@Valid
	@Schema(description = "The users who were present at the meeting")
	private List<UserWriteEO> presentAtMeeting;
	@Valid
	@Schema(description = "The threat catalogs to assess. Removing a catalog on update deletes the answers to its threats, and that cannot be undone")
	private List<ThreatCatalogReferenceEO> threatCatalogs;
	@Valid
	@Schema(description = "The assets, required for type ASSET")
	private List<AssetReferenceEO> assets;
	@Valid
	@Schema(description = "The register, required for type REGISTER")
	private EntityReferenceEO register;
	@Valid
	@Schema(description = "The supplier, required for type SUPPLIER")
	private EntityReferenceEO supplier;
	@Schema(description = "Whether to assess the consequences for the registered persons. Only used when creating. At least one of registered, organisation and society is required unless the risk assessment is external")
	private boolean registered;
	@Schema(description = "Whether to assess the consequences for the organisation. Only used when creating")
	private boolean organisation;
	@Schema(description = "Whether to assess the consequences for society. Only used when creating")
	private boolean society;
	@Schema(description = "Whether to assess authenticity for society. Only used when creating")
	private boolean authenticity;
	@Schema(description = "Whether the consequences are inherited from the registers of the assets, for type ASSET. Only used when creating")
	private boolean inherit;
	@Schema(description = "Comment")
	private String comment;
	@Valid
	@Schema(description = "Tags, identified by id")
	private List<TagEO> tags;
	@Schema(description = "Custom properties that can be set on the risk assessment, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
