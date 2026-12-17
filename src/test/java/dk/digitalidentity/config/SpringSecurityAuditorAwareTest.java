package dk.digitalidentity.config;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.security.SecurityUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SpringSecurityAuditorAwareTest {
	private static final ApiClient CLIENT = ApiClient.builder().id(1).name("Kildesystem").build();

	@AfterEach
	public void logout() {
		SecurityContextHolder.clearContext();
	}

	@Test
	public void anApiKeyIsTheAuditorUnlessItActsOnBehalfOfAUser() {
		SecurityUtil.loginSystemUser(List.of(), CLIENT);
		assertEquals(Optional.of("Kildesystem"), new SpringSecurityAuditorAware().getCurrentAuditor());

		SecurityUtil.loginApiUserOnBehalfOf(User.builder().uuid("bruger-uuid").userId("bruger").name("Bruger").build(), CLIENT);
		assertEquals(Optional.of("bruger-uuid"), new SpringSecurityAuditorAware().getCurrentAuditor());
	}
}
