package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ResponsibilityTransferResult")
public class ResponsibilityTransferResultEO {
	@Data
	@Builder
	@NoArgsConstructor
	@AllArgsConstructor
	@Schema(name = "ResponsibilityTransferSkipped")
	public static class Skipped {
		@Schema(description = "ID of the resource that was skipped")
		private Long id;
		@Schema(description = "The role the resource was asked to be transferred for")
		private ResponsibilityEO.Role role;
		@Schema(description = "Why it was skipped")
		private String reason;
	}

	@Schema(description = "What was transferred. An asset appears once per role if both were transferred")
	private List<ResponsibilityEO> transferred;
	@Schema(description = "What was asked for, but not transferred")
	private List<Skipped> skipped;
}
