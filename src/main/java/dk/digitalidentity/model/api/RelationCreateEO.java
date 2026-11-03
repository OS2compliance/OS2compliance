package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "RelationCreate")
public class RelationCreateEO {
	@NotNull
	@Schema(description = "ID of one of the two resources. It does not matter which is which", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long relatableId;
	@NotNull
	@Schema(description = "ID of the other resource", requiredMode = Schema.RequiredMode.REQUIRED)
	private Long relatedId;
	@Schema(description = "Properties of the relation itself")
	private Map<String, String> properties;
}
