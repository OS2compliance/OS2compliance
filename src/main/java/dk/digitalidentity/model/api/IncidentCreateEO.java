package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
@Schema(name = "IncidentCreate")
public class IncidentCreateEO {
	@NotEmpty
	@Schema(description = "Name of the incident", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "A draft does not have to answer the obligatory questions. Defaults to false")
	private boolean draft;
	@Valid
	@Schema(description = "The answers, each pointing at a question by fieldId. Questions that are left out are unanswered")
	private List<IncidentResponseEO> responses;
}
