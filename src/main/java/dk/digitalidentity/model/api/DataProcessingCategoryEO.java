package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "DataProcessingCategory", description = "A category of registered persons and the information processed about them")
public class DataProcessingCategoryEO {
	@NotBlank
	@Schema(description = "Identifier of the category of registered persons, from the choice list dp-categories-list", requiredMode = Schema.RequiredMode.REQUIRED)
	private String categoryIdentifier;
	@Schema(description = "Identifiers of the categories of information, from the choice lists dp-person-categories-list and dp-person-categories-sensitive-list")
	private Set<String> informationIdentifiers;
	@Schema(description = "Whether the information is passed on")
	private DataProcessingEO.Answer informationPassedOn;
	@Valid
	@Schema(description = "Receivers of the information")
	private List<DataProcessingReceiverEO> receivers;
	@Schema(description = "Comment on the receivers")
	private String receiverComment;
	@Schema(description = "Note")
	private String note;
}
