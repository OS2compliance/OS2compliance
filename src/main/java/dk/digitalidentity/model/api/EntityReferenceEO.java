package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "EntityReference", description = "A reference to another resource by its ID")
public class EntityReferenceEO {
	@NotNull
	@Schema(description = "Internal ID in OS2compliance", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long id;
	@Schema(description = "Name of the resource", accessMode = Schema.AccessMode.READ_ONLY)
	private String name;
}
