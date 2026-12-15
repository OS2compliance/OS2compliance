package dk.digitalidentity.controller.mvc.Admin;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.security.annotations.sections.RequireAdmin;
import dk.digitalidentity.service.ApiClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

@Controller
@RequireAdmin
// A key gives system-wide access, so the admin module role alone is not enough.
@PreAuthorize("hasRole('ROLE_administrator')")
@RequestMapping("developer/apikeys")
@RequiredArgsConstructor
public class ApiKeysController {
	// The name is written to created_by and updated_by, some of which hold 100 characters
	private static final int MAX_NAME_LENGTH = 100;
	private static final String REDIRECT_TO_LIST = "redirect:/developer/apikeys";
	private final ApiClientService apiClientService;

	public record ApiClientDTO(long id, String name, String keyEnding, boolean readOnly, boolean blocked, String iconPath) {
	}

	@GetMapping
	public String list(final Model model) {
		model.addAttribute("apiClients", apiClientService.findAll().stream()
			.map(c -> new ApiClientDTO(c.getId(), c.getName(), keyEnding(c.getApiKey()), c.isReadOnly(), c.isBlocked(), ApiClientService.iconPath(c)))
			.toList());
		return "developer/apikeys";
	}

	@PostMapping
	public String create(@RequestParam final String name,
			@RequestParam(defaultValue = "false") final boolean readOnly,
			@RequestParam(required = false) final MultipartFile icon,
			final RedirectAttributes redirectAttributes) throws IOException {
		if (isInvalidIcon(icon)) {
			return redirectRejectingIcon(redirectAttributes);
		}
		final ApiClient client = apiClientService.create(validName(name), readOnly, iconBytes(icon));
		return redirectShowingKey(client, redirectAttributes);
	}

	@PostMapping("{id}")
	public String update(@PathVariable final long id,
			@RequestParam final String name,
			@RequestParam(defaultValue = "false") final boolean readOnly,
			@RequestParam(defaultValue = "false") final boolean blocked,
			@RequestParam(required = false) final MultipartFile icon,
			final RedirectAttributes redirectAttributes) throws IOException {
		if (isInvalidIcon(icon)) {
			return redirectRejectingIcon(redirectAttributes);
		}
		apiClientService.update(client(id), validName(name), readOnly, blocked, iconBytes(icon));
		return REDIRECT_TO_LIST;
	}

	@PostMapping("{id}/renew")
	public String renew(@PathVariable final long id, final RedirectAttributes redirectAttributes) {
		final ApiClient client = client(id);
		apiClientService.renew(client);
		redirectAttributes.addFlashAttribute("renewed", true);
		return redirectShowingKey(client, redirectAttributes);
	}

	@PostMapping("{id}/delete")
	public String delete(@PathVariable final long id) {
		apiClientService.delete(client(id));
		return REDIRECT_TO_LIST;
	}

	private ApiClient client(final long id) {
		return apiClientService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	private static String redirectShowingKey(final ApiClient client, final RedirectAttributes redirectAttributes) {
		redirectAttributes.addFlashAttribute("newApiKey", client.getApiKey());
		redirectAttributes.addFlashAttribute("newApiKeyName", client.getName());
		return REDIRECT_TO_LIST;
	}

	private static String redirectRejectingIcon(final RedirectAttributes redirectAttributes) {
		redirectAttributes.addFlashAttribute("invalidIcon", true);
		return REDIRECT_TO_LIST;
	}

	// The size is checked first, so a large file is not read
	private static boolean isInvalidIcon(final MultipartFile icon) throws IOException {
		return icon != null && !icon.isEmpty()
				&& (icon.getSize() > ApiClientService.MAX_ICON_BYTES || ApiClientService.iconType(icon.getBytes()).isEmpty());
	}

	// null when no icon was chosen
	private static byte[] iconBytes(final MultipartFile icon) throws IOException {
		return icon == null || icon.isEmpty() ? null : icon.getBytes();
	}

	private static String validName(final String name) {
		if (!StringUtils.hasText(name) || name.strip().length() > MAX_NAME_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return name.strip();
	}

	// Short keys entered by hand would be given away by their last characters.
	private static String keyEnding(final String apiKey) {
		return apiKey != null && apiKey.length() >= 16 ? apiKey.substring(apiKey.length() - 4) : null;
	}
}
