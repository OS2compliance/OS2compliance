package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Responsibility", description = "Something a user is responsible for")
public class ResponsibilityEO {
	@Schema(name = "ResponsibilityRole", description = "The way the user is responsible for the resource")
	public enum Role {
		@Schema(description = "Ordinary responsibility, for example system owner of an asset")
		RESPONSIBLE,
		@Schema(description = "Oversight responsible of an asset, the field on the oversight tab. Only used for assets")
		OVERSIGHT_RESPONSIBLE
	}

	@Schema(description = "ID of the resource. IDs are unique across all kinds of resources")
	private Long id;
	@Schema(description = "The kind of resource")
	private RelationEO.Type type;
	@Schema(description = "The name of the resource")
	private String name;
	@Schema(description = "The way the user is responsible for the resource. An asset appears once per role if the user has both")
	private Role role;
}
