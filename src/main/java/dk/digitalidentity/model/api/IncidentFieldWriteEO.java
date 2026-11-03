package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@Schema(name = "IncidentFieldWrite")
public class IncidentFieldWriteEO {
	@NotBlank
	@Size(max = 2048)
	@Schema(description = "The question", requiredMode = Schema.RequiredMode.REQUIRED)
	private String question;
	@NotNull
	@Schema(description = "How the question is answered. It can be changed, but incidents that have already been logged keep the type they were logged with", requiredMode = Schema.RequiredMode.REQUIRED)
	private IncidentFieldEO.Type type;
	@Size(max = 255)
	@Schema(description = "The name of the column of the incident log that shows the answers to this question. Left out or empty means the question is not shown as a column")
	private String indexColumnName;
	@Schema(description = "The possible answers. Required for CHOICE_LIST and CHOICE_LIST_MULTIPLE, where every value needs a text. Ignored and cleared for the other types")
	private List<String> definedList;
	@Schema(description = "Whether the question has to be answered before an incident is no longer a draft")
	private boolean obligatoryAnswer;
}
