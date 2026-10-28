package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "StandardSectionUpdate")
public class StandardSectionUpdateEO {
	@NotNull
	@Schema(description = "Resource version, must always match current version when updating", requiredMode = Schema.RequiredMode.REQUIRED, example = VERSION_EXAMPLE)
	private Integer version;
	@NotNull
	@Schema(description = "How far the organisation is with the section", requiredMode = Schema.RequiredMode.REQUIRED)
	private StandardSectionEO.Status status;
	@NotNull
	@Schema(description = "Whether the section applies to the organisation", requiredMode = Schema.RequiredMode.REQUIRED)
	private Boolean selected;
	@Valid
	@Schema(description = "The user who is responsible for the section. Left out means nobody")
	private UserWriteEO responsibleUser;
	@Schema(description = "The reason for the status, for example why a section is not relevant")
	private String reason;
	@Schema(description = "How the organisation lives up to the section")
	private String description;
	@Schema(description = "NSIS practice, used by the NSIS standard")
	private String nsisPractice;
	@Schema(description = "NSIS smart, used by the NSIS standard")
	private String nsisSmart;
	@Schema(description = "Custom properties that can be set on the section, can be external identifier flags etc.")
	private Set<PropertyEO> properties;
	@Size(max = 200)
	@Schema(description = "The text of the section in the standard. Only the sections of standards that the organisation has made can be changed. Left out means unchanged")
	private String text;
}
