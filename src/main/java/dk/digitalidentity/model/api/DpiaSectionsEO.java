package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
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
@Schema(name = "DpiaSections")
public class DpiaSectionsEO {
	@Valid
	@Schema(description = "The sections of the template ordered like the DPIA form. When updating, only the sections that are sent are changed")
	private List<DpiaSectionEO> sections;
}
