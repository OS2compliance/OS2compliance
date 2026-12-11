package dk.digitalidentity.security;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static dk.digitalidentity.Constants.SYSTEM_USERID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

public class ApiSecurityFilterTest {
	private final ApiClientService apiClientService = mock(ApiClientService.class);
	private final UserService userService = mock(UserService.class);
	private final ApiSecurityFilter filter = new ApiSecurityFilter(apiClientService, userService);

	@AfterEach
	public void logout() {
		SecurityContextHolder.clearContext();
	}

	// Changes are recorded under the principal, so only a trusted client may name another one.
	@Test
	public void onBehalfOf_onlyForAClientAllowedToAndAnActiveUser() throws Exception {
		doReturn(Optional.empty()).when(userService).findByUserId(anyString());
		doReturn(Optional.of(User.builder().uuid("uuid-anna").userId("anna").name("Anna").build())).when(userService).findByUserId("anna");
		doReturn(Optional.of(ApiClient.builder().name("Trusted").onBehalfOf(true).build())).when(apiClientService).getClientByApiKey("trusted");
		doReturn(Optional.of(ApiClient.builder().name("Other").build())).when(apiClientService).getClientByApiKey("other");

		assertEquals("uuid-anna uuid-anna Anna (via Trusted)", principalFor("POST", "trusted", "anna", 200));
		assertEquals(SYSTEM_USERID + " " + SYSTEM_USERID + " Other", principalFor("POST", "other", "anna", 200));
		assertNull(principalFor("POST", "trusted", "left", 403));
		assertEquals(SYSTEM_USERID + " " + SYSTEM_USERID + " Trusted", principalFor("GET", "trusted", "left", 200));
	}

	private String principalFor(final String method, final String apiKey, final String onBehalfOf, final int expectedStatus) throws Exception {
		SecurityContextHolder.clearContext();
		final MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1/tasks");
		request.addHeader("ApiKey", apiKey);
		request.addHeader("On-Behalf-Of", onBehalfOf);
		final MockHttpServletResponse response = new MockHttpServletResponse();
		final AtomicReference<String> principal = new AtomicReference<>();
		// The auditing reads the principal, the audit log the token's user and name.
		filter.doFilter(request, response, (req, res) -> {
			final TokenUser token = (TokenUser) SecurityContextHolder.getContext().getAuthentication().getDetails();
			principal.set(SecurityUtil.getPrincipalUuid() + " " + token.getUsername() + " "
					+ token.getAttributes().get(RolePostProcessor.ATTRIBUTE_NAME));
		});
		assertEquals(expectedStatus, response.getStatus());
		return principal.get();
	}
}
