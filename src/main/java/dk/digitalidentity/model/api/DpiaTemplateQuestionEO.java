package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "DpiaTemplateQuestion", description = "A question of a section of the DPIA template")
public class DpiaTemplateQuestionEO {
	@Schema(description = "Internal ID in OS2compliance, used as questionId when answering", accessMode = Schema.AccessMode.READ_ONLY)
	private Long id;
	@Schema(description = "Order of the question in its section", accessMode = Schema.AccessMode.READ_ONLY)
	private Long sortKey;
	@Schema(description = "The question")
	private String question;
	@Schema(description = "Instructions for answering the question, as XHTML")
	private String instructions;
	@Schema(description = "The text a new answer starts with. It comes with OS2compliance and cannot be changed", accessMode = Schema.AccessMode.READ_ONLY)
	private String answerTemplate;
}
