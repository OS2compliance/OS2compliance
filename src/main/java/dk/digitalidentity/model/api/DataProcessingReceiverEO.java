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
@Schema(name = "DataProcessingReceiver")
public class DataProcessingReceiverEO {
	public enum Location {
		INSIDE_EU, OUTSIDE_EU
	}

	@NotBlank
	@Schema(description = "Identifier of the receiver, from the choice list dp-receiver-list", requiredMode = Schema.RequiredMode.REQUIRED)
	private String identifier;
	@Schema(description = "Where the receiver is located")
	private Location location;
}
