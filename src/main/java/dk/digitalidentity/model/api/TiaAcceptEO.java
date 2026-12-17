package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TiaAccept")
public class TiaAcceptEO {
	@NotNull
	@Valid
	@Schema(description = "The user who accepts the TIA, who is written on the acceptance since the API has no logged in user", requiredMode = Schema.RequiredMode.REQUIRED)
	private UserWriteEO acceptedBy;
	@Schema(description = "A comment on the acceptance")
	private String comment;
}
