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
@Schema(name = "Standard", description = "A standard with groups and sections, such as ISO 27001 or a standard an organisation has made itself")
public class StandardEO {
	@Schema(description = "Identifier of the standard, which its sections are placed under")
	private String identifier;
	@Schema(description = "Name of the standard")
	private String name;
	@Schema(description = "True for standards that organisations have made themselves. Only those can be changed and deleted. The standards that come with OS2compliance cannot", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean supporting;
	@Schema(description = "All groups and sections of the standard, each group followed by its sections and ordered like the standard. Only included when fetching a single standard", accessMode = Schema.AccessMode.READ_ONLY)
	private List<StandardSectionEO> sections;
}
