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
@Schema(name = "ChoiceList", description = "A list of choices that other resources refer to by identifier, such as document types and register statuses")
public class ChoiceListEO {
	@Schema(description = "Identifier of the list, which the application and other resources refer to")
	private String identifier;
	@Schema(description = "Name of the list")
	private String name;
	@Schema(description = "Whether more than one value can be chosen from the list")
	private Boolean multiSelect;
	@Schema(description = "Whether values can be added to the list and renamed. Only the values that were made by a user can be deleted")
	private boolean customizable;
	@Schema(description = "The values of the list ordered by identifier. Only included when fetching a single list")
	private List<ChoiceListValueEO> values;
}
