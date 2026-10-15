package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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
@Schema(name = "DpiaScreening", description = "The screening that decides whether a DPIA is needed")
public class DpiaScreeningEO {
	@Schema(description = "The conclusion, calculated from the answers. Cannot be set", accessMode = Schema.AccessMode.READ_ONLY)
	private DpiaEO.ScreeningConclusion conclusion;
	@Valid
	@Schema(description = "All screening questions with the answer given to each. When updating, answers that are left out or empty are removed")
	private List<DpiaScreeningAnswerEO> answers;
}
