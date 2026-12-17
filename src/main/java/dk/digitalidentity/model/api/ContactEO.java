package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Contact", description = "A contact person")
public class ContactEO {
	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE)
	private Integer version;
	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "Name of the contact person")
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
