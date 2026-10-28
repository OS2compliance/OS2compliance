package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.EmailTemplateEO;
import dk.digitalidentity.model.api.EmailTemplateWriteEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.EmailTemplate;
import dk.digitalidentity.model.entity.enums.EmailTemplateType;
import dk.digitalidentity.service.EmailTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/email-templates")
@Tag(name = "Email templates resource")
@RequiredArgsConstructor
public class EmailTemplateApiController {
	// The largest code point of the characters the database can store
	private static final int LAST_3_BYTE_CODE_POINT = 0xFFFF;
	private static final char REPLACEMENT_CHARACTER = '\uFFFD';

	private final EmailTemplateService emailTemplateService;

	@Operation(summary = "List all email templates", description = "There is one template for each type of mail. Templates that nobody has changed have the text that comes with OS2compliance.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All email templates"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<EmailTemplateEO> list() {
		return Arrays.stream(EmailTemplateType.values())
				.map(type -> toEO(type, emailTemplateService.findByTemplateType(type)))
				.toList();
	}

	@Operation(summary = "Fetch an email template")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get an email template"),
			@ApiResponse(responseCode = "400", description = "Unknown type", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{type}", produces = "application/json")
	public EmailTemplateEO read(@PathVariable final EmailTemplateType type) {
		return toEO(type, emailTemplateService.findByTemplateType(type));
	}

	@Operation(summary = "Update an email template", description = "Replaces the title, the message and whether the mail is sent. A template that has not been changed before is created. Characters outside the basic multilingual plane, such as emojis, are replaced with a replacement character, since the database cannot store them. Templates have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{type}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final EmailTemplateType type, @Valid @RequestBody final EmailTemplateWriteEO templateEO) {
		final EmailTemplate template = emailTemplateService.findByTemplateType(type);
		template.setTemplateType(type);
		template.setTitle(toValid3ByteUtf8(templateEO.getTitle()));
		template.setMessage(toValid3ByteUtf8(templateEO.getMessage()));
		template.setEnabled(templateEO.getEnabled());
		emailTemplateService.save(template);
	}

	private static String toValid3ByteUtf8(final String value) {
		final StringBuilder builder = new StringBuilder(value.length());
		value.codePoints().forEach(codePoint -> {
			if (codePoint > LAST_3_BYTE_CODE_POINT) {
				builder.append(REPLACEMENT_CHARACTER);
			} else {
				builder.appendCodePoint(codePoint);
			}
		});
		return builder.toString();
	}

	private static EmailTemplateEO toEO(final EmailTemplateType type, final EmailTemplate template) {
		return EmailTemplateEO.builder()
				.type(EmailTemplateEO.Type.valueOf(type.name()))
				.description(type.getMessage())
				.title(template.getTitle())
				.message(template.getMessage())
				.enabled(template.isEnabled())
				.placeholders(type.getEmailTemplatePlaceholders().stream()
						.map(placeholder -> EmailTemplateEO.Placeholder.builder()
								.placeholder(placeholder.getPlaceholder())
								.description(placeholder.getDescription())
								.build())
						.toList())
				.build();
	}
}
