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
@Schema(name = "TagDetail", description = "A tag that can be put on tasks, registers, documents and other resources")
public class TagDetailEO {
	public enum Color {
		GREY, BLUE, INDIGO, PURPLE, PINK, RED, ORANGE, YELLOW, GREEN, TEAL, CYAN, WHITE, BLACK
	}

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY)
	private Long id;
	@NotBlank
	@Schema(description = "The text of the tag. It has to be unique", requiredMode = Schema.RequiredMode.REQUIRED)
	private String value;
	@Schema(description = "The colour of the tag. Defaults to GREY")
	private Color color;
	@Schema(description = "The colour as a hex code", accessMode = Schema.AccessMode.READ_ONLY)
	private String colorHexCode;
	@Schema(description = "Whether the tag is shown in the year wheel")
	private boolean yearWheel;
}
