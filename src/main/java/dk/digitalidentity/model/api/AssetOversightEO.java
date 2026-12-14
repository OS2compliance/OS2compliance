package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_CONCLUSION_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_DBS_LINK_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_DOCUMENTATION_LINK_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ASSET_OVERSIGHT_STATUS_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.TASK_DATE_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "AssetOversight", description = "An oversight (tilsyn) that has been carried out on an asset")
public class AssetOversightEO {
	public enum Status {
		RED, YELLOW, GREEN
	}

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "The user responsible for the oversight")
	private UserEO responsibleUser;
	@Schema(description = "The supervision model used, a value of the choice list supervision-model")
	private ChoiceValueEO supervisionModel;
	@Schema(description = "The conclusion of the oversight", example = ASSET_OVERSIGHT_CONCLUSION_EXAMPLE)
	private String conclusion;
	@Schema(description = "The outcome of the oversight", example = ASSET_OVERSIGHT_STATUS_EXAMPLE)
	private Status status;
	@Schema(description = "A link to the report in DBS", example = ASSET_OVERSIGHT_DBS_LINK_EXAMPLE)
	private String dbsLink;
	@Schema(description = "A link to the internal documentation", example = ASSET_OVERSIGHT_DOCUMENTATION_LINK_EXAMPLE)
	private String internalDocumentationLink;
	@Schema(description = "The date the oversight was carried out", example = TASK_DATE_EXAMPLE)
	private LocalDate creationDate;
	@Schema(description = "The next oversight date the oversight set on the asset", example = TASK_DATE_EXAMPLE)
	private LocalDate newInspectionDate;
}
