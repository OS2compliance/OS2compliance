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
	@Schema(description = "The IDs of the resources to transfer the ordinary responsibility for, see the responsibilities of the user with the role RESPONSIBLE. If both this and oversightAssetIds are left out, everything the user is responsible for is transferred, oversight responsibility included. If only oversightAssetIds is given, nothing is transferred here. An empty list transfers nothing")
	private List<Long> relatableIds;
	@Schema(description = "The IDs of the assets to transfer the oversight responsibility for, see the responsibilities of the user with the role OVERSIGHT_RESPONSIBLE. If both this and relatableIds are left out, everything the user is responsible for is transferred, oversight responsibility included. If only relatableIds is given, no oversight responsibility is transferred. An empty list transfers nothing")
	private List<Long> oversightAssetIds;
}
