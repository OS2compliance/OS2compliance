package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.security.SecurityUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * En *_OWNER_ONLY-rolle giver kun adgang til poster brugeren er ansvarlig for - rollen alene er ikke nok.
 */
@Transactional
@AutoConfigureMockMvc
public class OwnerOnlyAccessTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@Autowired private UserDao userDao;
	@Autowired private ThreatAssessmentDao threatAssessmentDao;
	@PersistenceContext private EntityManager em;

	private User owner;
	private User outsider;

	@BeforeEach
	void setup() {
		owner = user("Ansvarlig");
		outsider = user("Uden tilknytning");
	}

	static Stream<Arguments> riskAssessmentRequests() {
		return Stream.of(
				Arguments.of(HttpMethod.DELETE, "/risks/{id}"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/edit"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/profile"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/revision"),
				Arguments.of(HttpMethod.GET, "/risks/external/{id}/edit"),
				Arguments.of(HttpMethod.POST, "/risks/{id}/customthreats/create"),
				Arguments.of(HttpMethod.POST, "/risks/{id}/customthreats/edit"));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("riskAssessmentRequests")
	public void outsiderIsRejectedOnRiskAssessment(final HttpMethod method, final String path) throws Exception {
		final Long id = riskAssessment().getId();

		mockMvc.perform(request(method, path, id).with(csrf().asHeader()).with(as(outsider))
						.param("threatType", "Trussel"))
				.andExpect(status().isForbidden());

		flushAndClear();
		final ThreatAssessment reloaded = threatAssessmentDao.findById(id).orElseThrow();
		assertThat(reloaded.isDeleted()).isFalse();
		assertThat(reloaded.getCustomThreats()).isEmpty();
	}

	@Test
	public void responsibleCanDeleteRiskAssessment() throws Exception {
		final Long id = riskAssessment().getId();

		mockMvc.perform(delete("/risks/{id}", id).with(csrf().asHeader()).with(as(owner)))
				.andExpect(status().isOk());

		flushAndClear();
		assertThat(threatAssessmentDao.findById(id).orElseThrow().isDeleted()).isTrue();
	}

	private ThreatAssessment riskAssessment() {
		final ThreatAssessment assessment = new ThreatAssessment();
		assessment.setName("Risikovurdering");
		assessment.setThreatAssessmentType(ThreatAssessmentType.SCENARIO);
		assessment.setResponsibleUser(owner);
		return threatAssessmentDao.save(assessment);
	}

	private User user(final String name) {
		final User user = new User();
		user.setName(name);
		user.setActive(true);
		return userDao.save(user);
	}

	private void flushAndClear() {
		em.flush();
		em.clear();
	}

	/** Brugerrollen har alle *_OWNER_ONLY-rettigheder. */
	private static RequestPostProcessor as(final User user) {
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(user.getUuid(), null,
				SecurityUtil.getUserRoles().stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet()));
		auth.setDetails(TokenUser.builder().cvr("1234556").username(user.getUuid()).build());
		return authentication(auth);
	}
}
