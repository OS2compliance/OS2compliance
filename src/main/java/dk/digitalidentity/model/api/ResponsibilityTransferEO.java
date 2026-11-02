package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
@Schema(name = "ResponsibilityTransfer")
public class ResponsibilityTransferEO {
	@NotBlank
	@Schema(description = "The uuid of the user who gives up the responsibility. The user can be inactive", requiredMode = Schema.RequiredMode.REQUIRED)
	private String transferFrom;
	@NotBlank
	@Schema(description = "The uuid of the active user who takes over the responsibility", requiredMode = Schema.RequiredMode.REQUIRED)
	private String transferTo;
	@Schema(description = "The IDs of the resources to transfer, see the responsibilities of the user. Left out means everything the user is responsible for. An empty list transfers nothing")
	private List<Long> relatableIds;
}
