package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "IncidentResponse", description = "The answer to one question of the incident setup")
public class IncidentResponseEO {
	@NotNull
	@Schema(description = "ID of the question this answers, see /incident-fields. Missing on old answers whose question has been deleted, those cannot be changed", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long fieldId;
	@Schema(description = "The question as it was when the incident was created", accessMode = Schema.AccessMode.READ_ONLY)
	private String question;
	@Schema(description = "The type of the question", accessMode = Schema.AccessMode.READ_ONLY)
	private IncidentFieldEO.Type type;
	@Schema(description = "Order of the question in the incident form", accessMode = Schema.AccessMode.READ_ONLY)
	private long sortKey;
	@Schema(description = "Whether the question has to be answered before the incident is no longer a draft", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean obligatoryAnswer;
	@Schema(description = "The possible answers of a choice list question", accessMode = Schema.AccessMode.READ_ONLY)
	private List<String> definedList;
	@Schema(description = "Answer to TEXT and LINK questions")
	private String answerText;
	@Schema(description = "Answer to DATE questions")
	private LocalDate answerDate;
	@Schema(description = "Answer to ASSET(S), SUPPLIER(S), USER(S) and ORGANIZATION(S) questions: asset and supplier IDs, user and organisation unit uuids. The singular types take at most one")
	private List<String> answerElements;
	@Schema(description = "Answer to CHOICE_LIST and CHOICE_LIST_MULTIPLE questions, values from the definedList. CHOICE_LIST takes at most one")
	private List<String> answerChoices;
}
