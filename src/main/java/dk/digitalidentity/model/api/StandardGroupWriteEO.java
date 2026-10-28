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
@Schema(name = "StandardGroupWrite")
public class StandardGroupWriteEO {
	@NotBlank
	@Pattern(regexp = "[0-9]+(\\.[0-9]+)*", message = "may only contain digits separated by dots")
	@Schema(description = "The number of the group, such as 1 or 5.2. It is the start of the numbers of the sections of the group and has to be unique in the standard. At most 9 digits", requiredMode = Schema.RequiredMode.REQUIRED)
	private String number;
	@NotBlank
	@Size(max = 255)
	@Schema(description = "The text of the group", requiredMode = Schema.RequiredMode.REQUIRED)
	private String text;
}
