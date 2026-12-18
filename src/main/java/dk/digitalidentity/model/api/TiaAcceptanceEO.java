package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "TiaAcceptance", description = "Whether the transfer impact assessment of an asset has been accepted")
public class TiaAcceptanceEO {
	@Schema(description = "Whether the TIA has been accepted. An accepted TIA is locked for editing")
	private boolean accepted;
	@Schema(description = "The date it was accepted")
	private LocalDate acceptedDate;
	@Schema(description = "The uuid of the user who accepted it")
	private String acceptedByUuid;
	@Schema(description = "The name of the user who accepted it")
	private String acceptedByName;
	@Schema(description = "The comment that was given when it was accepted")
	private String acceptedComment;
}
