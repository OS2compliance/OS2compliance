package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Set;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "StandardSection", description = "A group or a section of a standard, and how the organisation lives up to it. Groups of standards that organisations have made themselves are only headings, so they have none of the fields that follow the section")
public class StandardSectionEO {
	public enum Status {
		READY, IN_PROGRESS, NOT_STARTED, NOT_RELEVANT
	}

	@Schema(description = "Identifier of the section in the standard, used to address it", accessMode = Schema.AccessMode.READ_ONLY)
	private String identifier;
	@Schema(description = "Identifier of the group or section it belongs to. Empty for the top level", accessMode = Schema.AccessMode.READ_ONLY)
	private String parentIdentifier;
	@Schema(description = "The number of the section in the standard, such as 1.3", accessMode = Schema.AccessMode.READ_ONLY)
	private String number;
	@Schema(description = "The text of the section in the standard", accessMode = Schema.AccessMode.READ_ONLY)
	private String text;
	@Schema(description = "Security level of the section, used by some of the standards that come with OS2compliance", accessMode = Schema.AccessMode.READ_ONLY)
	private String securityLevel;
	@Schema(description = "Order of the section among the sections of its group", accessMode = Schema.AccessMode.READ_ONLY)
	private Integer sortKey;

	@Schema(description = "Internal ID in OS2compliance", accessMode = Schema.AccessMode.READ_ONLY, example = ID_EXAMPLE)
	private Long id;
	@Schema(description = "Resource version, must always match current version when updating", example = VERSION_EXAMPLE)
	private Integer version;
	@Schema(description = "Resource creation date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime createdAt;
	@Schema(description = "Name of creator", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String createdBy;
	@Schema(description = "Resource update date", accessMode = Schema.AccessMode.READ_ONLY, example = OFFSET_DATE_TIME_EXAMPLE)
	private OffsetDateTime updatedAt;
	@Schema(description = "Name of updater", accessMode = Schema.AccessMode.READ_ONLY, example = USER_EXAMPLE)
	private String updatedBy;
	@Schema(description = "The number and the text of the section as it is shown in lists and relations", accessMode = Schema.AccessMode.READ_ONLY)
	private String name;
	@Schema(description = "How far the organisation is with the section")
	private Status status;
	@Schema(description = "Whether the section applies to the organisation. A section that is not selected is left out of the progress")
	private Boolean selected;
	@Schema(description = "The user who is responsible for the section")
	private UserEO responsibleUser;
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
}
