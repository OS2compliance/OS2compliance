package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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
@Schema(name = "DataProcessing", description = "How a register processes data, who has access, how long it is stored and who receives it")
public class DataProcessingEO {
	public enum Answer {
		YES, NO, UNKNOWN
	}

	@Schema(description = "Who has access, from the choice list dp-access-who-list")
	private Set<String> accessWhoIdentifiers;
	@Schema(description = "How many have access, from the choice list dp-access-count-list")
	private String accessCountIdentifier;
	@Schema(description = "How many persons are processed, from the choice list dp-count-processing-list")
	private String personCountIdentifier;
	@Schema(description = "Free text on the types of personal information")
	private String typesOfPersonalInformationFreetext;
	@Schema(description = "How long the information is stored, from the choice list dp-person-storage-duration-list")
	private Set<String> storageTimeIdentifiers;
	@Schema(description = "Whether there is a deletion procedure")
	private Answer deletionProcedure;
	@Schema(description = "Link to the deletion procedure")
	private String deletionProcedureLink;
	@Schema(description = "Elaboration on the storage")
	private String elaboration;
	@Schema(description = "Whether the deletion procedure applies to all information")
	private boolean deletionAppliesToAll;
	@Schema(description = "Whether there is a user management procedure")
	private Answer userManagementProcedure;
	@Schema(description = "Link to the user management procedure")
	private String userManagementProcedureLink;
	@Schema(description = "Whether there is a logging procedure")
	private Answer loggingProcedure;
	@Schema(description = "Link to the logging procedure")
	private String loggingProcedureLink;
	@Schema(description = "Remarks")
	private String remarks;
	@Valid
	@Schema(description = "Categories of registered persons")
	private List<DataProcessingCategoryEO> personCategories;
}
