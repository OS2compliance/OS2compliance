package dk.digitalidentity.model.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "EmailTemplate", description = "The text of one of the mails OS2compliance sends. There is one template per type, and they cannot be created or deleted")
public class EmailTemplateEO {
	public enum Type {
		RISK_REMINDER, TASK_RESPONSIBLE, RISK_REPORT, RISK_REPORT_TO_SIGN, TASK_REMINDER, INACTIVE_USERS,
		DPIA_REPORT, DPIA_REPORT_TO_SIGN, ASSET_SYSTEM_CREATED, ASSET_SYSTEM_DEACTIVATED, ASSET_INACTIVATED_TASKS
	}

	@Data
	@Builder
	@NoArgsConstructor
	@AllArgsConstructor
	@Schema(name = "EmailTemplatePlaceholder")
	public static class Placeholder {
		@Schema(description = "The text to put in the title or the message, it is replaced when the mail is sent")
		private String placeholder;
		@Schema(description = "What the placeholder is replaced with")
		private String description;
	}

	@Schema(description = "When the mail is sent", accessMode = Schema.AccessMode.READ_ONLY)
	private Type type;
	@Schema(description = "A description of when the mail is sent", accessMode = Schema.AccessMode.READ_ONLY)
	private String description;
	@Schema(description = "The subject of the mail")
	private String title;
	@Schema(description = "The text of the mail as HTML")
	private String message;
	@Schema(description = "Whether the mail is sent")
	private Boolean enabled;
	@Schema(description = "The placeholders that can be used in the title and the message of this template", accessMode = Schema.AccessMode.READ_ONLY)
	private List<Placeholder> placeholders;
}
