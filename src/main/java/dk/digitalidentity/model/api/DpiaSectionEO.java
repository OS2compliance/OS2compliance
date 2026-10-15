package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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
@Schema(name = "DpiaSection", description = "A section of the template and the answers the DPIA has given to its questions")
public class DpiaSectionEO {
	@NotNull
	@Schema(description = "ID of the section in the template", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long sectionId;
	@Schema(description = "Heading of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private String heading;
	@Schema(description = "Explanation of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private String explainer;
	@Schema(description = "Whether the section can be left out of the DPIA", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean canOptOut;
	@Schema(description = "Whether the section is part of the DPIA. Kept when left out, and a section that is new to the DPIA becomes selected")
	private Boolean selected;
	@Valid
	@Schema(description = "The answers. When updating, only the answers that are sent are changed")
	private List<DpiaAnswerEO> answers;
}
