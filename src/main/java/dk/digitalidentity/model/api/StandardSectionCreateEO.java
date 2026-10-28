package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
@Schema(name = "StandardSectionCreate")
public class StandardSectionCreateEO {
	@NotBlank
	@Size(max = 200)
	@Schema(description = "The text of the section. The number is made from the number of the group and is placed last in the group", requiredMode = Schema.RequiredMode.REQUIRED)
	private String text;
}
