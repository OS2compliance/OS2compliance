package dk.digitalidentity.security;

import dk.digitalidentity.security.annotations.sections.RequireAsset;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.security.annotations.sections.RequireDPIA;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class SectionAccessInterceptorTest {

	@RequireAsset
	static class AssetController {
		@RequireConfiguration
		public void configuration() {
		}

		@RequireAsset
		@RequireDPIA
		public void sharedWithDpia() {
		}
	}

	private final SectionAccessInterceptor interceptor = new SectionAccessInterceptor();

	@AfterEach
	void clear() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void methodLevelSectionOverridesClassLevel() throws Exception {
		assertThat(SectionAccessInterceptor.resolveRequiredSections(AssetController.class.getMethod("configuration"), AssetController.class))
				.containsExactly(Roles.SECTION_CONFIGURATION);
	}

	@Test
	void multipleSectionsMeansAnyOf() throws Exception {
		loginWith(Roles.SECTION_DPIA);
		assertThat(preHandle(AssetController.class, "sharedWithDpia")).isTrue();
	}

	private boolean preHandle(final Class<?> controller, final String method) throws Exception {
		final Object bean = controller.getDeclaredConstructor().newInstance();
		final HandlerMethod handlerMethod = new HandlerMethod(bean, controller.getMethod(method));
		return interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), handlerMethod);
	}

	private void loginWith(final String... roles) {
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("u", null,
				Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()));
	}
}
