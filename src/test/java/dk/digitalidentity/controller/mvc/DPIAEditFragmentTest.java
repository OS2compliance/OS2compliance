package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.DPIAService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class DPIAEditFragmentTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@Autowired private DPIAService dpiaService;

	@Test
	public void superuserCanChangeRiskOwner() throws Exception {
		final DPIA dpia = dpiaService.create(List.of(), "Konsekvensanalyse", null, null, null);

		final String html = mockMvc.perform(get("/dpia/{id}/edit", dpia.getId()).with(superuser()))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		final Matcher select = Pattern.compile("<select[^>]*id=\"editUserSelect\"[^>]*>").matcher(html);
		assertThat(select.find()).isTrue();
		assertThat(select.group()).doesNotContain("disabled");
	}

	private static RequestPostProcessor superuser() {
		final String uuid = UUID.randomUUID().toString();
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(uuid, null,
				SecurityUtil.getSuperUserRoles().stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet()));
		auth.setDetails(TokenUser.builder().cvr("1234556").username(uuid).build());
		return authentication(auth);
	}
}
