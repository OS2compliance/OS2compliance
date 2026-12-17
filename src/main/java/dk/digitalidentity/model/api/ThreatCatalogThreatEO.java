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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ThreatCatalogThreat", description = "A threat in a threat catalog")
public class ThreatCatalogThreatEO {
	@Size(max = 255)
	@Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "may only contain letters, digits, dots, dashes and underscores")
	@Schema(description = "Identifier of the threat, which risk assessments refer to as catalogThreatIdentifier. Optional when creating, and a unique one is made when it is left out. It cannot be changed afterwards")
	private String identifier;
	@NotBlank
	@Schema(description = "The type of the threat, used to group the threats of a catalog. Threats are moved within their type", requiredMode = Schema.RequiredMode.REQUIRED)
	private String threatType;
	@NotBlank
	@Schema(description = "Description of the threat", requiredMode = Schema.RequiredMode.REQUIRED)
	private String description;
	@Schema(description = "Order of the threat within its type. A new threat is placed last, use move-up and move-down to move it", accessMode = Schema.AccessMode.READ_ONLY)
	private Long sortKey;
	@Schema(description = "Whether the threat is about the rights of the registered persons. Only set by the catalogs that come with OS2compliance", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean rights;
	@Schema(description = "Whether the threat has been answered in a risk assessment", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean inUse;
}
