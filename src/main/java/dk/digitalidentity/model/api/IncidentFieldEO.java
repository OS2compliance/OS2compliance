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
@Schema(name = "IncidentField", description = "A question in the incident setup. Every incident has an answer for each question")
public class IncidentFieldEO {
	public enum Type {
		TEXT, DATE, ASSET, ASSETS, USER, USERS, SUPPLIER, SUPPLIERS, ORGANIZATION, ORGANIZATIONS, CHOICE_LIST, CHOICE_LIST_MULTIPLE, LINK
	}

	@Schema(description = "Internal ID in OS2compliance, used as fieldId when answering")
	private Long id;
	@Schema(description = "The question")
	private String question;
	@Schema(description = "The type decides how the question is answered. TEXT and LINK use answerText, DATE uses answerDate, ASSET, SUPPLIER, USER and ORGANIZATION use one entry in answerElements, the plural types use several, and CHOICE_LIST and CHOICE_LIST_MULTIPLE use answerChoices")
	private Type type;
	@Schema(description = "Order of the question in the incident form")
	private long sortKey;
	@Schema(description = "Name of the column in the incident log, if the question is shown there")
	private String indexColumnName;
	@Schema(description = "The possible answers of a choice list question")
	private List<String> definedList;
	@Schema(description = "Whether the question has to be answered before the incident is no longer a draft")
	private boolean obligatoryAnswer;
}
