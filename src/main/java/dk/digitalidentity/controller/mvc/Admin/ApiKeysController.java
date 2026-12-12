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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequireAdmin
// A key gives system-wide access, so the admin module role alone is not enough.
@PreAuthorize("hasRole('ROLE_administrator')")
@RequestMapping("developer/apikeys")
@RequiredArgsConstructor
public class ApiKeysController {
	private static final int MAX_NAME_LENGTH = 255;
	private final ApiClientService apiClientService;

	public record ApiClientDTO(long id, String name, String keyEnding, boolean readOnly, boolean onBehalfOf) {
	}

	@GetMapping
	public String list(final Model model) {
		model.addAttribute("apiClients", apiClientService.findAll().stream()
			.map(c -> new ApiClientDTO(c.getId(), c.getName(), keyEnding(c.getApiKey()), c.isReadOnly(), c.isOnBehalfOf()))
			.toList());
		return "developer/apikeys";
	}

	@PostMapping
	public String create(@RequestParam final String name,
			@RequestParam(defaultValue = "false") final boolean readOnly,
			@RequestParam(defaultValue = "false") final boolean onBehalfOf,
			final RedirectAttributes redirectAttributes) {
		final ApiClient client = apiClientService.create(validName(name), readOnly, onBehalfOf);
		redirectAttributes.addFlashAttribute("newApiKey", client.getApiKey());
		redirectAttributes.addFlashAttribute("newApiKeyName", client.getName());
		return "redirect:/developer/apikeys";
	}

	@PostMapping("{id}")
	public String update(@PathVariable final long id,
			@RequestParam final String name,
			@RequestParam(defaultValue = "false") final boolean readOnly,
			@RequestParam(defaultValue = "false") final boolean onBehalfOf) {
		apiClientService.update(client(id), validName(name), readOnly, onBehalfOf);
		return "redirect:/developer/apikeys";
	}

	@PostMapping("{id}/delete")
	public String delete(@PathVariable final long id) {
		apiClientService.delete(client(id));
		return "redirect:/developer/apikeys";
	}

	private ApiClient client(final long id) {
		return apiClientService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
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
