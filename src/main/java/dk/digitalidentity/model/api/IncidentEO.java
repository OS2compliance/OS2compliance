package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

import static dk.digitalidentity.model.api.Examples.ID_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.OFFSET_DATE_TIME_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.USER_EXAMPLE;
import static dk.digitalidentity.model.api.Examples.VERSION_EXAMPLE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Incident", description = "A logged incident, such as a data breach")
public class IncidentEO {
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
	@Schema(description = "Name of the incident", requiredMode = Schema.RequiredMode.REQUIRED)
	private String name;
	@Schema(description = "A draft does not have to answer the obligatory questions")
	private boolean draft;
	@Schema(description = "The answers, one for each question, ordered like the incident form")
	private List<IncidentResponseEO> responses;
}
