package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.RegisterDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.RegisterService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@Transactional
@AutoConfigureMockMvc
public class RegisterCopyControllerTest extends BaseIntegrationTest {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private RegisterService registerService;
	@Autowired
	private RegisterDao registerDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private UserDao userDao;
	@PersistenceContext
	private EntityManager em;

	@Test
	public void copyDialogSuggestsTheNameOfTheOriginal() throws Exception {
		final Register source = register("Original");

		mockMvc.perform(get("/registers/{id}/copy", source.getId()))
				.andExpect(status().isOk())
				.andExpect(view().name("registers/copyForm"))
				.andExpect(content().string(containsString("Kopi af Original")));
	}

	@Test
	public void createsTheCopyAndRedirectsToIt() throws Exception {
		final Register source = register("Original");

		mockMvc.perform(post("/registers/{id}/copy", source.getId()).with(csrf().asHeader()).param("name", "  Kopi af Original  "))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("/registers/*"));

		flushAndClear();
		final Register copy = registerService.findByName("Kopi af Original").orElseThrow();
		assertThat(copy.getId()).isNotEqualTo(source.getId());
	}

	@Test
	public void blankNameIsRejected() throws Exception {
		final Register source = register("Original");
		final long countBefore = registerDao.count();

		mockMvc.perform(post("/registers/{id}/copy", source.getId()).with(csrf().asHeader()).param("name", "   "))
				.andExpect(status().isBadRequest());

		flushAndClear();
		assertThat(registerDao.count()).isEqualTo(countBefore);
	}

	@Test
	public void tooLongNameIsRejected() throws Exception {
		final Register source = register("Original");
		final long countBefore = registerDao.count();

		mockMvc.perform(post("/registers/{id}/copy", source.getId()).with(csrf().asHeader())
						.param("name", "x".repeat(RegisterService.NAME_MAX_LENGTH + 1)))
				.andExpect(status().isBadRequest());

		flushAndClear();
		assertThat(registerDao.count()).isEqualTo(countBefore);
	}

	@Test
	public void unknownRegisterGivesNotFound() throws Exception {
		mockMvc.perform(get("/registers/{id}/copy", 999999999L))
				.andExpect(status().isNotFound());
	}

	@Test
	public void userWithoutCreateAllCannotCopy() throws Exception {
		final Register source = register("Original");
		final User owner = user("Ansvarlig");

		mockMvc.perform(get("/registers/{id}/copy", source.getId()).with(as(owner)))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/registers/{id}/copy", source.getId()).with(csrf().asHeader()).with(as(owner)).param("name", "Kopi"))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(registerService.findByName("Kopi")).isEmpty();
	}

	private Register register(final String name) {
		final Register register = new Register();
		register.setName(name);
		register.setStatus(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		return registerService.save(register);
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

	/** The user role only has the *_OWNER_ONLY permissions. */
	private static RequestPostProcessor as(final User user) {
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(user.getUuid(), null,
				SecurityUtil.getUserRoles().stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet()));
		auth.setDetails(TokenUser.builder().cvr("1234556").username(user.getUuid()).build());
		return authentication(auth);
	}
}
