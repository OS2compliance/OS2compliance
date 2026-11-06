package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.servlet.error.DefaultErrorAttributes;
import org.springframework.boot.web.servlet.error.ErrorAttributes;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.saml2.provider.service.authentication.Saml2AuthenticationException;
import org.springframework.security.web.WebAttributes;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class DefaultController implements ErrorController {
	private final ErrorAttributes errorAttributes = new DefaultErrorAttributes();
    private final UserService userService;
	private final AssetService assetService;
	private final ChoiceService choiceService;

	/** Moduler i samme rækkefølge som navigationen. Bruges når brugeren ikke har adgang til dashboardet. */
	public static final List<Map.Entry<String, String>> MODULE_START_PAGES = List.of(
			Map.entry(Roles.SECTION_STANDARD, "/standards"),
			Map.entry(Roles.SECTION_REGISTER, "/registers"),
			Map.entry(Roles.SECTION_ASSET, "/assets"),
			Map.entry(Roles.SECTION_DBS, "/dbs/assets"),
			Map.entry(Roles.SECTION_SUPPLIER, "/suppliers"),
			Map.entry(Roles.SECTION_RISK_ASSESSMENT, "/risks"),
			Map.entry(Roles.SECTION_DPIA, "/dpia"),
			Map.entry(Roles.SECTION_DOCUMENT, "/documents"),
			Map.entry(Roles.SECTION_TASK, "/tasks"),
			Map.entry(Roles.SECTION_INCIDENT, "/incidents/logs"),
			Map.entry(Roles.SECTION_REPORT, "/reports"),
			Map.entry(Roles.SECTION_ADMIN, "/admin/inactive"),
			Map.entry(Roles.SECTION_SETTINGS, "/settings/form"),
			Map.entry(Roles.SECTION_CONFIGURATION, "/assets/measures/schema")
	);

	@Transactional
    @GetMapping("/dashboard")
    @RequireReadOwnerOnly
	public String index(final Model model) {
        if (SecurityUtil.isLoggedIn()) {
			// Brugere uden dashboard-modulet sendes til det første modul de har adgang til
			if (!SecurityUtil.isOperationAllowed(Roles.SECTION_DASHBOARD)) {
				final var startPage = MODULE_START_PAGES.stream()
						.filter(e -> SecurityUtil.isOperationAllowed(e.getKey()))
						.map(Map.Entry::getValue)
						.findFirst();
				if (startPage.isPresent()) {
					return "redirect:" + startPage.get();
				}
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
            final var userUuid = SecurityUtil.getLoggedInUserUuid();
            if(userUuid != null) {
                final User user = userService.findByUuid(userUuid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
                model.addAttribute("user", user);
				model.addAttribute("roleString", SecurityUtil.getUserRoleString());

				model.addAttribute("possibleDocumentTypes", choiceService.findChoiceValuesForListIdentifier("document-type"));
            }


			model.addAttribute("isSystemOwner", assetService.isSystemOwnerAnywhere(userUuid));

            return "dashboard";
        }
        return "index";
    }

	@RequestMapping(value = "/error", produces = "text/html")
	public String errorPage(final Model model, final HttpServletRequest request) {
		Exception authException = (Exception) request.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
		if (authException == null && request.getSession() != null) {
			authException = (Exception) request.getSession().getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
		}
		final Map<String, Object> body = getErrorAttributes(new ServletWebRequest(request));
        model.addAllAttributes(body);
        if (authException instanceof Saml2AuthenticationException && authException.getCause() instanceof UsernameNotFoundException) {
			return "errors/userNotFound";
        }
		return "error";
	}

	@RequestMapping(value = "/error", produces = "application/json")
	public ResponseEntity<Map<String, Object>> errorJSON(final HttpServletRequest request) {
		final Map<String, Object> body = getErrorAttributes(new ServletWebRequest(request));
		HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
		try {
			status = HttpStatus.valueOf((int) body.get("status"));
		} catch (final Exception ignored) { }

		return new ResponseEntity<>(body, status);
	}

	private Map<String, Object> getErrorAttributes(final WebRequest request) {
		return errorAttributes.getErrorAttributes(request, ErrorAttributeOptions.defaults());
	}
}
