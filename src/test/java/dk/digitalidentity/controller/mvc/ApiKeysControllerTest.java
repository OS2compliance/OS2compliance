package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class ApiKeysControllerTest extends BaseIntegrationTest {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ApiClientDao apiClientDao;

	@Test
	public void newKeyIsShownOnceAndNotInTheList() throws Exception {
		final String key = (String) mockMvc.perform(post("/developer/apikeys").with(csrf().asHeader())
					.param("name", " Integration ").param("readOnly", "true"))
				.andExpect(redirectedUrl("/developer/apikeys"))
				.andReturn().getFlashMap().get("newApiKey");

		final ApiClient client = apiClientDao.findByApiKey(key).orElseThrow();
		assertThat(client.getName()).isEqualTo("Integration");
		assertThat(client.isReadOnly()).isTrue();
		assertThat(client.isOnBehalfOf()).isFalse();

		mockMvc.perform(get("/developer/apikeys"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Integration")))
				.andExpect(content().string(not(containsString(key))));
	}

	@Test
	public void adminModuleRoleAloneCannotCreateKeys() throws Exception {
		final long before = apiClientDao.count();
		final Set<SamlGrantedAuthority> roles = Stream.concat(SecurityUtil.getUserRoles().stream(), Stream.of(Roles.SECTION_ADMIN))
				.map(SamlGrantedAuthority::new).collect(Collectors.toSet());

		mockMvc.perform(post("/developer/apikeys").with(csrf().asHeader())
					.with(authentication(new UsernamePasswordAuthenticationToken("bruger", null, roles)))
					.param("name", "Integration"))
				.andExpect(status().isForbidden());

		assertThat(apiClientDao.count()).isEqualTo(before);
	}
}
