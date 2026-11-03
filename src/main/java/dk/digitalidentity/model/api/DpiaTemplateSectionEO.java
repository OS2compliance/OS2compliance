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
@Schema(name = "DpiaTemplateSection", description = "A section of the DPIA template, which every DPIA gets its sections from")
public class DpiaTemplateSectionEO {
	@Schema(description = "Internal ID in OS2compliance, used as sectionId when answering", accessMode = Schema.AccessMode.READ_ONLY)
	private Long id;
	@Schema(description = "Order of the section in the template", accessMode = Schema.AccessMode.READ_ONLY)
	private Long sortKey;
	@Schema(description = "Identifier of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private String identifier;
	@Schema(description = "Heading of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private String heading;
	@Schema(description = "Explanation of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private String explainer;
	@Schema(description = "Whether the organisation can opt out of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean canOptOut;
	@Schema(description = "Whether the organisation has opted out of the section", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean hasOptedOut;
	@Schema(description = "The questions that have not been deleted, ordered like the template", accessMode = Schema.AccessMode.READ_ONLY)
	private List<DpiaTemplateQuestionEO> questions;
}
