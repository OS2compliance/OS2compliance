package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
@Schema(name = "ThreatCatalog", description = "A catalog of threats that risk assessments can assess")
public class ThreatCatalogEO {
	@Size(max = 255)
	@Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "may only contain letters, digits, dots, dashes and underscores")
	@Schema(description = "Identifier of the catalog. Optional when creating, and a unique one is made when it is left out. It cannot be changed afterwards")
	private String identifier;
	@NotBlank
	@Schema(description = "Name of the catalog", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "Whether the catalog is left out of the list the user interface offers when a risk assessment is made. It can still be chosen through the API. Defaults to false")
	private boolean hidden;
	@Schema(description = "Whether risk assessments use the catalog", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean inUse;
	@Schema(description = "The threats of the catalog ordered by type and then order. Only included when fetching a single catalog", accessMode = Schema.AccessMode.READ_ONLY)
	private List<ThreatCatalogThreatEO> threats;
}
