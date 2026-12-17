package dk.digitalidentity.controller.rest.Admin;

import dk.digitalidentity.event.EmailEvent;
import dk.digitalidentity.mapping.RelatableMapper;
import dk.digitalidentity.model.dto.EmailTemplateDTO;
import dk.digitalidentity.model.dto.RelatableDTO;
import dk.digitalidentity.model.dto.SourceSystemDTO;
import dk.digitalidentity.model.entity.EmailTemplate;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.sections.RequireAdmin;
import dk.digitalidentity.service.AssetFieldOwnershipService.Client;
import dk.digitalidentity.service.EmailTemplateService;
import dk.digitalidentity.service.MailImageService;
import dk.digitalidentity.service.RelatableService;
import dk.digitalidentity.service.ResponsibilityTransferService;
import dk.digitalidentity.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("rest/admin")
@RequireAdmin
@RequiredArgsConstructor
public class AdminRestController {
    private final UserService userService;
    private final RelatableService relatableService;
    private final RelatableMapper relatableMapper;
    private final EmailTemplateService emailTemplateService;
    private final ApplicationEventPublisher eventPublisher;
	private final ResponsibilityTransferService responsibilityTransferService;
	private final MailImageService mailImageService;


	@RequireUpdateAll
    @PostMapping(value = "mailtemplate/save")
    @ResponseBody
    public ResponseEntity<String> updateTemplate(@RequestBody EmailTemplateDTO emailTemplateDTO, @RequestParam("tryEmail") boolean tryEmail) {
        toValid3ByteUTF8String(emailTemplateDTO);

        if (tryEmail) {
            final User user = userService.currentUser();
            if (user != null) {
                String email = user.getEmail();
                if (email != null) {
                    final EmailEvent emailEvent = EmailEvent.builder()
                        .email(email)
                        .subject(emailTemplateDTO.getTitle())
                        .message(emailTemplateDTO.getMessage())
						.templateType(null)
                        .build();

                    eventPublisher.publishEvent(emailEvent);

                    return new ResponseEntity<>("Test email sendt til " + email, HttpStatus.OK);
                }
            }

            return new ResponseEntity<>("Du har ingen email adresse registreret!", HttpStatus.CONFLICT);
        }
        else {

            EmailTemplate template = emailTemplateService.findById(emailTemplateDTO.getId());
            if (template == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }

            template.setMessage(emailTemplateDTO.getMessage());
            template.setTitle(emailTemplateDTO.getTitle());
            template.setEnabled(emailTemplateDTO.isEnabled());
            emailTemplateService.save(template);
        }

        return new ResponseEntity<>(HttpStatus.OK);
    }

	/** maintainedBy: the API key that maintains the system owners of the asset, so it cannot be transferred; null if none. */
	public record ResponsibilityDTO(Long id, String name, String type, String typeMessage, SourceSystemDTO maintainedBy) {
	}

    @RequireUpdateAll
    @GetMapping("responsibilities/{uuid}")
    public ResponseEntity<List<ResponsibilityDTO>> getResponsibilities(@PathVariable final String uuid) {
        final User sourceUser = userService.findByUuidIncludingInactive(uuid).orElse(null);
        if (sourceUser == null) {
            return ResponseEntity.ok(List.of());
        }

        final List<Relatable> relatables = relatableService.findAllNotDeleted().stream()
                .filter(relatable -> relatableService.findResponsibleUsers(relatable).stream()
                        .anyMatch(user -> user != null && user.getUuid().equals(uuid)))
                .collect(Collectors.toList());

        final Map<Long, Client> maintainers = responsibilityTransferService.apiClientsMaintainingSystemOwners(relatables);
        return ResponseEntity.ok(relatables.stream()
                .map(relatable -> {
                    final Client client = maintainers.get(relatable.getId());
                    return new ResponsibilityDTO(relatable.getId(), relatable.getName(), relatable.getRelationType().name(),
                            relatable.getRelationType().getMessage(), client == null ? null : SourceSystemDTO.of(client));
                })
                .toList());
    }

	@RequireUpdateAll
	@GetMapping("responsibilities/{uuid}/oversight")
	public ResponseEntity<List<RelatableDTO>> getOversightResponsibilities(@PathVariable final String uuid) {
		final List<Relatable> assets = List.copyOf(responsibilityTransferService.findOversightTransferable(uuid));
		return ResponseEntity.ok(relatableMapper.toDTO(assets));
	}

	public record TransferResponsibilityDTO(String transferFrom, String transferTo, List<Long> relatableIds, List<Long> oversightAssetIds) {
		public TransferResponsibilityDTO {
			relatableIds = relatableIds != null ? relatableIds : List.of();
			oversightAssetIds = oversightAssetIds != null ? oversightAssetIds : List.of();
		}
	}

	/** maintainedBy: the API key that maintains the system owners, if that is why it was skipped. */
	public record SkippedDTO(long id, String role, String maintainedBy) {
	}

	@RequireUpdateAll
	@PostMapping("transfer/responsibilities")
	public List<SkippedDTO> transferResponsibilities(@RequestBody final TransferResponsibilityDTO dto) {
		final User targetUser = userService.findByUuid(dto.transferTo()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		// Only what the user has chosen is transferred, and what the user is not responsible for is skipped
		return responsibilityTransferService.transfer(dto.transferFrom(), targetUser, dto.relatableIds(), dto.oversightAssetIds()).skipped().stream()
				.map(skipped -> new SkippedDTO(skipped.id(),
						skipped.role() == ResponsibilityTransferService.Role.OVERSIGHT_RESPONSIBLE ? "oversight" : "responsible",
						skipped.maintainedBy()))
				.toList();
	}

    /*
     * we can store anything above 3 bytes - so replace it with the ?-icon
     * found here: https://stackoverflow.com/questions/9260836/how-to-replace-remove-4-byte-characters-from-a-utf-8-string-in-java
     */
    public void toValid3ByteUTF8String(EmailTemplateDTO emailTemplateDTO)  {
        String LAST_3_BYTE_UTF_CHAR = "\uFFFF";
        String REPLACEMENT_CHAR = "\uFFFD";
        String message = emailTemplateDTO.getMessage();
        final int length = message.length();
        StringBuilder builder = new StringBuilder(length);
        for (int offset = 0; offset < length; ) {
            final int codepoint = message.codePointAt(offset);

            // do something with the codepoint
            if (codepoint > LAST_3_BYTE_UTF_CHAR.codePointAt(0)) {
                builder.append(REPLACEMENT_CHAR);
            } else {
                if (Character.isValidCodePoint(codepoint)) {
                    builder.appendCodePoint(codepoint);
                } else {
                    builder.append(REPLACEMENT_CHAR);
                }
            }
            offset += Character.charCount(codepoint);
        }

        emailTemplateDTO.setMessage(builder.toString());
    }

	public record MailImageUploadResponse(String url) {}

	// CKEditor reads the message from error.message
	public record MailImageUploadError(ErrorMessage error) {
		public record ErrorMessage(String message) {}
	}

	@RequireUpdateAll
	@PostMapping(value = "mailtemplate/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<?> uploadMailImage(@RequestParam("upload") final MultipartFile file) throws IOException {
		try {
			return ResponseEntity.ok(new MailImageUploadResponse(mailImageService.store(file.getBytes())));
		}
		catch (final MailImageService.MailImageException e) {
			return mailImageError(e.getMessage());
		}
	}

	private static ResponseEntity<MailImageUploadError> mailImageError(final String message) {
		return ResponseEntity.badRequest().body(new MailImageUploadError(new MailImageUploadError.ErrorMessage(message)));
	}
}
