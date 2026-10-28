package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ContactCreate")
public class ContactCreateEO {
	@NotEmpty
	@Schema(description = "Name of the contact person", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "The role of the contact person")
	private String role;
	@Schema(description = "Phone number")
	private String phone;
	@Schema(description = "Email address")
	private String mail;
	@Schema(description = "Custom properties that can be set on the contact, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
}
