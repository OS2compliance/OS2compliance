package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
@Schema(name = "DpiaScreeningAnswer", description = "The answer to one screening question")
public class DpiaScreeningAnswerEO {
	@NotBlank
	@Schema(description = "Identifier of the screening question", requiredMode = Schema.RequiredMode.REQUIRED)
	private String choiceIdentifier;
	@Schema(description = "The question", accessMode = Schema.AccessMode.READ_ONLY)
	private String question;
	@Schema(description = "The category of the question. Answers that point to a risk in more than one category give a red conclusion", accessMode = Schema.AccessMode.READ_ONLY)
	private String category;
	@Schema(description = "The possible answers", accessMode = Schema.AccessMode.READ_ONLY)
	private List<ChoiceValueEO> possibleAnswers;
	@Schema(description = "Identifier of the chosen answer, one of the possible answers. Empty if the question is not answered")
	private String answer;
}
