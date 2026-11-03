package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ThreatCatalogReference")
public class ThreatCatalogReferenceEO {
	@NotBlank
	@Schema(description = "Identifier of the threat catalog", requiredMode = Schema.RequiredMode.REQUIRED)
	private String identifier;
	@Schema(description = "Name of the threat catalog", accessMode = Schema.AccessMode.READ_ONLY)
	private String name;
}
