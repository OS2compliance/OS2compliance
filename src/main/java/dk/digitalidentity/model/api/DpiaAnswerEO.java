package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "DpiaAnswer", description = "The answer to one question of a section")
public class DpiaAnswerEO {
	@NotNull
	@Schema(description = "ID of the question in the template", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long questionId;
	@Schema(description = "The question", accessMode = Schema.AccessMode.READ_ONLY)
	private String question;
	@Schema(description = "Instructions for answering the question", accessMode = Schema.AccessMode.READ_ONLY)
	private String instructions;
	@Schema(description = "The answer as HTML. It is cleaned to XHTML when saved, like in the user interface, so what is read can differ from what was sent. An empty response removes the answer")
	private String response;
}
