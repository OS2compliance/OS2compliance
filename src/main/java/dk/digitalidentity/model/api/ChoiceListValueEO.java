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
@Schema(name = "ChoiceListValue", description = "A value in a choice list")
public class ChoiceListValueEO {
	@Schema(description = "Internal ID in OS2compliance, used to address the value", accessMode = Schema.AccessMode.READ_ONLY)
	private Long id;
	@Size(max = 255)
	@Pattern(regexp = "^[A-Za-z0-9._-]*$", message = "may only contain letters, digits, dots, dashes and underscores")
	@Schema(description = "Identifier of the value, which other resources refer to. Optional when creating, and a unique one is made when it is left out. It cannot be changed afterwards")
	private String identifier;
	@NotBlank
	@Schema(description = "The text shown to users", requiredMode = Schema.RequiredMode.REQUIRED)
	private String caption;
	@Schema(description = "Description of the value")
	private String description;
	@Schema(description = "Whether the value was made by a user and can be deleted. Values that come with OS2compliance cannot be deleted, but they can be renamed", accessMode = Schema.AccessMode.READ_ONLY)
	private boolean editable;
	@Schema(description = "Identifier of a list of sub choices, used by some built-in values", accessMode = Schema.AccessMode.READ_ONLY)
	private String childListIdentifier;
	@Schema(description = "Lower limit, used by some built-in values", accessMode = Schema.AccessMode.READ_ONLY)
	private Long limitLower;
	@Schema(description = "Upper limit, used by some built-in values", accessMode = Schema.AccessMode.READ_ONLY)
	private Long limitUpper;
}
