package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import dk.digitalidentity.model.entity.ChoiceValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "AssetUpdate")
public class AssetUpdateEO {
    @NotNull
    @Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE, requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer version;
    @NotEmpty
    @Schema(description = "Name of the asset", requiredMode = Schema.RequiredMode.REQUIRED, example = ASSET_NAME_EXAMPLE)
    private String name;
    @Schema(description = "System owners")
    private List<UserWriteEO> systemOwners;
    @Schema(description = "Asset description", example = ASSET_DESCRIPTION_EXAMPLE)
    private String description;
    @Schema(description = "Type of the asset")
    private AssetTypeUpdateEO assetType;
    @Schema(description = "Status of the data processing agreement", example = ASSET_DPA_EXAMPLE)
    private AssetEO.DataProcessingAgreementStatus dataProcessingAgreementStatus;
    @Schema(description = "Date of the data processing agreement", example = ASSET_DPA_DATE_EXAMPLE)
    private LocalDate dataProcessingAgreementDate;
    @Schema(description = "Link to data processing agreement", example = ASSET_DPA_LINK_EXAMPLE)
    private String dataProcessingAgreementLink;
    @Schema(description = "Supervising model", example = ASSET_DPA_SUPERVISION_EXAMPLE)
    private ChoiceValue supervisoryModel;
    @Schema(description = "Next inspection setting", example = ASSET_DPA_INSPECTION_SETTING_EXAMPLE)
    private AssetEO.NextInspection nextInspection;
    @Schema(description = "Next inspection date", example = ASSET_DPA_DATE_EXAMPLE)
    private LocalDate nextInspectionDate;
    @Schema(description = "Status of the asset", example = ASSET_STATUS_EXAMPLE)
    private AssetEO.AssetStatus assetStatus;
    @Schema(description = "Criticality of the asset", example = ASSET_CRITICALITY_EXAMPLE)
    private AssetEO.Criticality criticality;
	@Schema(description = "Category of the asset. GREEN, YELLOW, WHITE and RED always refer to the original categories, even if they have been renamed. Any other value is the name of a category in the 'Kategori af aktiv' choice list", example = "GREEN")
	private String assetCategory;
    @Schema(description = "Socially critical flag", example = ASSET_SOC_CRITICALITY_EXAMPLE)
    private boolean sociallyCritical;
    @Schema(description = "Emergency plan link", example = ASSET_EMERGENCY_LINK_EXAMPLE)
    private String emergencyPlanLink;
    @Schema(description = "Reestablishment plan link", example = ASSET_RE_ESTAB_LINK_EXAMPLE)
    private String reEstablishmentPlanLink;
    @Schema(description = "Contract link", example = ASSET_CONTRACT_LINK_EXAMPLE)
    private String contractLink;
    @Schema(description = "Contract date", example = ASSET_DPA_DATE_EXAMPLE)
    private LocalDate contractDate;
    @Schema(description = "Contract termination date", example = ASSET_DPA_DATE_EXAMPLE)
    private LocalDate contractTermination;
    @Schema(description = "Contract termination notice", example = ASSET_CONTRACT_TERMINATION_NOTICE_EXAMPLE)
    private String terminationNotice;
    @Schema(description = "Archiving flag", example = ASSET_ARCHIVE_EXAMPLE)
    private AssetEO.ArchiveDuty archive;
    @Schema(description = "Supplier")
    private SupplierWriteEO supplier;
    @Schema(description = "Sub suppliers")
    private List<SupplierWriteEO> subSuppliers;
    @Schema(description = "Responsible users")
    private List<UserWriteEO> responsibleUsers;
    @Schema(description = "Custom properties that can be set on the asset, can be external identifier flags etc.")
    private Set<PropertyEO> properties;
	@Schema(description = "Product links", example = ASSET_PRODUCT_LINKS_EXAMPLE)
	private List<String> productLinks;
	@Schema(description = "Operation responsible users. Left out, they are kept, an empty list removes them. A user not already linked must be active")
	private List<UserWriteEO> operationResponsibleUsers;
	@Schema(description = "Whether the asset is active. Left out, it is kept")
	private Boolean active;
	@Schema(description = "Usage of AI in the asset. Left out, it is kept")
	private AssetEO.AiStatus aiStatus;
	@Schema(description = "Departments. Left out, they are kept, an empty list removes them")
	private List<OrganisationUnitEO> departments;
	@Schema(description = "The fields your system maintains on the asset. They are locked in OS2compliance and marked with the name and icon of your API key. Left out, they are kept, and a field not listed is released")
	private List<@NotNull AssetFieldEO> maintainedFields;
}
