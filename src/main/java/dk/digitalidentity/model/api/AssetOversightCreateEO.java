package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_CONCLUSION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_DBS_LINK_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_DOCUMENTATION_LINK_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_STATUS_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "AssetOversightCreate")
public class AssetOversightCreateEO {
	@NotNull
	@Valid
	@Schema(description = "The user who carried out the oversight, who is written on the oversight and on the log of the oversight task", requiredMode = Schema.RequiredMode.REQUIRED)
	private UserWriteEO responsibleUser;
	@Valid
	@Schema(description = "The supervision model used, a value of the choice list supervision-model. Defaults to the supervision model of the asset")
	private ChoiceValueEO supervisionModel;
	@Size(max = 4096)
	@Schema(description = "The conclusion of the oversight", example = ASSET_OVERSIGHT_CONCLUSION_EXAMPLE)
	private String conclusion;
	@NotNull
	@Schema(description = "The outcome of the oversight", requiredMode = Schema.RequiredMode.REQUIRED, example = ASSET_OVERSIGHT_STATUS_EXAMPLE)
	private AssetOversightEO.Status status;
	@Size(max = 1024)
	@Schema(description = "A link to the report in DBS. https:// is added when it has no scheme, and the result must fit within 1024 characters", example = ASSET_OVERSIGHT_DBS_LINK_EXAMPLE)
	private String dbsLink;
	@Size(max = 1024)
	@Schema(description = "A link to the internal documentation. https:// is added when it has no scheme, and the result must fit within 1024 characters", example = ASSET_OVERSIGHT_DOCUMENTATION_LINK_EXAMPLE)
	private String internalDocumentationLink;
	@Schema(description = "The date the oversight was carried out. Defaults to today", example = TASK_DATE_EXAMPLE)
	private LocalDate creationDate;
	@Schema(description = "The next oversight date of the asset. Required when the oversight frequency of the asset is DATE and rejected otherwise. For interval frequencies the date is the creation date plus the interval, and for frequency DBS or no frequency the next oversight date is cleared", example = TASK_DATE_EXAMPLE)
	private LocalDate newInspectionDate;
}
