package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "DpiaTemplateQuestionWrite")
public class DpiaTemplateQuestionWriteEO {
	@NotBlank
	@Size(max = 255)
	@Schema(description = "The question", requiredMode = Schema.RequiredMode.REQUIRED)
	private String question;
	@Schema(description = "Instructions for answering the question as HTML. It is cleaned to XHTML when saved, like in the user interface. Left out means no instructions")
	private String instructions;
	@Schema(description = "When updating: the ID of the section the question is moved to. The question is then placed last in that section. Left out means it stays where it is. Not used when creating, where the section is in the path")
	private Long sectionId;
}
