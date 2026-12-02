package dk.digitalidentity.mapping;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.dto.enums.AllowedAction;
import dk.digitalidentity.model.entity.grid.RegisterGrid;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.security.SecurityUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

public class RegisterMapperCopyActionTest extends BaseIntegrationTest {
	@Autowired
	private RegisterMapper mapper;

	@Test
	public void userWithCreateAllCanCopy() {
		assertThat(mapper.toDTO(grid(), Map.of()).getAllowedActions()).contains(AllowedAction.COPY);
	}

	@Test
	public void userWithoutCreateAllCannotCopy() {
		final SecurityContext original = SecurityContextHolder.getContext();
		try {
			SecurityContextHolder.setContext(contextWithRoles(SecurityUtil.getUserRoles()));

			assertThat(mapper.toDTO(grid(), Map.of()).getAllowedActions()).doesNotContain(AllowedAction.COPY);
		} finally {
			SecurityContextHolder.setContext(original);
		}
	}

	private static RegisterGrid grid() {
		final RegisterGrid grid = new RegisterGrid();
		grid.setId(1L);
		grid.setName("Behandlingsaktivitet");
		return grid;
	}

	private static SecurityContext contextWithRoles(final Set<String> roles) {
		final SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(new UsernamePasswordAuthenticationToken("some-user-uuid", null,
				roles.stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet())));
		return context;
	}
}
