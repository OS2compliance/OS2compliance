package dk.digitalidentity.security;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * A user with a singular section-role can only see that specific section
 */
@AutoConfigureMockMvc
class ModuleRestrictionIntegrationTest extends BaseIntegrationTest {
	private static final String USER_UUID = "5d1e1c7a-7c4e-4d1e-9a3b-2f7a0c9d0e11";

	private static final Map<String, String> MODULE_PAGES = new LinkedHashMap<>();
	static {
		MODULE_PAGES.put(Roles.SECTION_STANDARD, "/standards");
		MODULE_PAGES.put(Roles.SECTION_REGISTER, "/registers");
		MODULE_PAGES.put(Roles.SECTION_ASSET, "/assets");
		MODULE_PAGES.put(Roles.SECTION_DBS, "/dbs/assets");
		MODULE_PAGES.put(Roles.SECTION_SUPPLIER, "/suppliers");
		MODULE_PAGES.put(Roles.SECTION_RISK_ASSESSMENT, "/risks");
		MODULE_PAGES.put(Roles.SECTION_DPIA, "/dpia");
		MODULE_PAGES.put(Roles.SECTION_DOCUMENT, "/documents");
		MODULE_PAGES.put(Roles.SECTION_TASK, "/tasks");
		MODULE_PAGES.put(Roles.SECTION_INCIDENT, "/incidents/logs");
	}

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private UserDao userDao;

	@BeforeEach
	void setup() {
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("modul").name("Modul Bruger").roles(Set.of()).build());
	}

	@AfterEach
	void tearDown() {
		userDao.deleteById(USER_UUID);
	}

	@Test
	void userWithOneSectionOnlyReachesThatModule() throws Exception {
		for (final String section : MODULE_PAGES.keySet()) {
			final RequestPostProcessor user = as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, section));
			for (final Map.Entry<String, String> page : MODULE_PAGES.entrySet()) {
				final int status = mockMvc.perform(get(page.getValue()).with(user)).andReturn().getResponse().getStatus();
				if (page.getKey().equals(section)) {
					assertThat(status).as("%s med %s", page.getValue(), section).isNotEqualTo(403);
				} else {
					assertThat(status).as("%s med %s", page.getValue(), section).isEqualTo(403);
				}
			}
		}
	}

	@Test
	void restEndpointsWithMethodLevelCrudAnnotationAreModuleRestricted() throws Exception {
		final RequestPostProcessor dpiaOnly = as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, Roles.SECTION_DPIA));
		assertThat(status("/rest/assets/export-metadata", dpiaOnly)).isEqualTo(403);
		assertThat(status("/rest/tasks/export-metadata", dpiaOnly)).isEqualTo(403);
		assertThat(status("/rest/risks/export-metadata", dpiaOnly)).isEqualTo(403);
	}

	@Test
	void sharedEndpointsRequireTheModuleTheyExpose() throws Exception {
		final RequestPostProcessor taskOnly = as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, Roles.SECTION_TASK));
		assertThat(status("/statistic/asset", taskOnly)).isEqualTo(403);
		assertThat(status("/statistic/chart/asset/entityList?entityIds=1", taskOnly)).isEqualTo(403);
		assertThat(status("/statistic/chart/dpia/1", taskOnly)).isEqualTo(403);
		assertThat(status("/rest/users/inactive/export-metadata", taskOnly)).isEqualTo(403);
		assertThat(status("/admin/log/mail/list", as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, Roles.SECTION_CONFIGURATION)))).isEqualTo(403);
		assertThat(status("/admin/log/mail/list", as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, Roles.SECTION_ADMIN)))).isNotEqualTo(403);
	}

	@Test
	void reportPdfIsNotAvailableToArbitraryUsers() throws Exception {
		// a report that does not exist is a 404, but never the file for a user without any relation to it
		assertThat(status("/sign/pdf/999999", as(Set.of(Roles.READ_OWNER_ONLY, Roles.AUTHENTICATED, Roles.SECTION_TASK)))).isEqualTo(404);
		assertThat(status("/sign/pdf/signed/999999", as(Set.of(Roles.READ_OWNER_ONLY, Roles.AUTHENTICATED, Roles.SECTION_TASK)))).isEqualTo(404);
	}

	@Test
	void navigationOnlyShowsAccessibleModules() throws Exception {
		final String html = mockMvc.perform(get("/dpia").with(as(Set.of(Roles.READ_ALL, Roles.AUTHENTICATED, Roles.SECTION_DPIA))))
				.andReturn().getResponse().getContentAsString();
		final String nav = html.substring(html.indexOf("id=\"mainnav-container\""), html.indexOf("</nav>", html.indexOf("id=\"mainnav-container\"")));

		assertThat(nav).contains("href=\"/dpia\"");
		for (final String hidden : Set.of("/dashboard", "/standards", "/registers", "/assets", "/suppliers", "/risks", "/documents", "/tasks", "/incidents/logs", "/dbs/assets")) {
			assertThat(nav).as("navigation må ikke vise %s", hidden).doesNotContain("href=\"" + hidden + "\"");
		}
	}

	@Test
	void userWithoutDashboardSectionIsSentToFirstAccessibleModule() throws Exception {
		final var assetOnly = as(Set.of(Roles.READ_OWNER_ONLY, Roles.AUTHENTICATED, Roles.SECTION_ASSET));
		assertThat(mockMvc.perform(get("/dashboard").with(assetOnly)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/assets");

		final var withDashboard = as(Set.of(Roles.READ_OWNER_ONLY, Roles.AUTHENTICATED, Roles.SECTION_DASHBOARD, Roles.SECTION_ASSET));
		assertThat(mockMvc.perform(get("/dashboard").with(withDashboard)).andReturn().getResponse().getRedirectedUrl()).isNull();
	}

	@Test
	void administratorAndSuperuserStillReachEverything() throws Exception {
		for (final Set<String> roles : Set.of(SecurityUtil.getAdminRoles(), SecurityUtil.getSuperUserRoles())) {
			final Set<String> withAuth = new java.util.HashSet<>(roles);
			withAuth.add(Roles.AUTHENTICATED);
			for (final String page : MODULE_PAGES.values()) {
				assertThat(status(page, as(withAuth))).as(page).isNotEqualTo(403);
			}
		}
	}

	private int status(final String url, final RequestPostProcessor user) throws Exception {
		return mockMvc.perform(get(url).with(user)).andReturn().getResponse().getStatus();
	}

	private static RequestPostProcessor as(final Set<String> roles) {
		final Set<SamlGrantedAuthority> authorities = roles.stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet());
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(USER_UUID, null, authorities);
		auth.setDetails(TokenUser.builder().cvr("12345678").username(USER_UUID).attributes(new HashMap<>()).authorities(authorities).build());
		return authentication(auth);
	}
}
