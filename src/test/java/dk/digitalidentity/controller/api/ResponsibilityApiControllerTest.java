package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.service.ApiClientService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link ResponsibilityApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class ResponsibilityApiControllerTest extends BaseIntegrationTest {
	private static final String FROM = "20000000-0000-0000-0000-000000000001";
	private static final String TO = "20000000-0000-0000-0000-000000000002";
	private static final String OTHER = "20000000-0000-0000-0000-000000000003";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		userDao.save(User.builder().active(true).uuid(FROM).userId("fra").name("Fra Bruger").build());
		userDao.save(User.builder().active(true).uuid(TO).userId("til").name("Til Bruger").build());
		userDao.save(User.builder().active(true).uuid(OTHER).userId("anden").name("Anden Bruger").build());
	}

	@Test
	public void whatAUserIsResponsibleForIsListed() throws Exception {
		createTask("Min opgave", FROM, OTHER);
		createRegister("Min fortegnelse", FROM);
		createAssessment("Min risikovurdering", FROM);
		createTask("Andens opgave", OTHER);
		flushAndClear();

		mockMvc.perform(get("/api/v1/users/{uuid}/responsibilities", FROM).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[*].name", containsInAnyOrder("Min opgave", "Min fortegnelse", "Min risikovurdering")))
				.andExpect(jsonPath("$[*].type", containsInAnyOrder("TASK", "REGISTER", "THREAT_ASSESSMENT")));
		mockMvc.perform(get("/api/v1/users/{uuid}/responsibilities", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void everythingCanBeTransferredAndTaskKeepsItsOtherResponsibleUsers() throws Exception {
		final int task = createTask("Min opgave", FROM, OTHER);
		final int register = createRegister("Min fortegnelse", FROM);
		final int assessment = createAssessment("Min risikovurdering", FROM);
		flushAndClear();

		mockMvc.perform(post("/api/v1/responsibilities/transfer")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"transferFrom\": \"%s\", \"transferTo\": \"%s\" }".formatted(FROM, TO)))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.transferred.length()").value(3))
				.andExpect(jsonPath("$.skipped").isEmpty());
		flushAndClear();

		mockMvc.perform(get("/api/v1/tasks/{id}", task).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUsers[*].uuid", containsInAnyOrder(TO, OTHER)));
		mockMvc.perform(get("/api/v1/registers/{id}", register).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUsers[*].uuid", containsInAnyOrder(TO)));
		mockMvc.perform(get("/api/v1/risk-assessments/{id}", assessment).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUser.uuid").value(TO));
		mockMvc.perform(get("/api/v1/users/{uuid}/responsibilities", FROM).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(get("/api/v1/users/{uuid}/responsibilities", TO).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3));
	}

	@Test
	public void onlyTheChosenResourcesAreTransferredAndTheRestIsReported() throws Exception {
		final int chosen = createTask("Valgt opgave", FROM);
		createTask("Ikke valgt", FROM);
		final int someonesElse = createTask("Andens opgave", OTHER);
		flushAndClear();

		mockMvc.perform(post("/api/v1/responsibilities/transfer")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"transferFrom\": \"%s\", \"transferTo\": \"%s\", \"relatableIds\": [ %d, %d, 999999999 ] }".formatted(FROM, TO, chosen, someonesElse)))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.transferred.length()").value(1))
				.andExpect(jsonPath("$.transferred[0].id").value(chosen))
				.andExpect(jsonPath("$.skipped.length()").value(2))
				.andExpect(jsonPath("$.skipped[*].id", containsInAnyOrder(someonesElse, 999999999)));
		flushAndClear();

		mockMvc.perform(get("/api/v1/users/{uuid}/responsibilities", FROM).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].name").value("Ikke valgt"));
		mockMvc.perform(get("/api/v1/tasks/{id}", someonesElse).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUsers[*].uuid", containsInAnyOrder(OTHER)));
	}

	@Test
	public void invalidTransfersAreRejected() throws Exception {
		assertTransferStatus("{ \"transferFrom\": \"%s\", \"transferTo\": \"%s\" }".formatted(FROM, FROM), 400);
		assertTransferStatus("{ \"transferFrom\": \"%s\", \"transferTo\": \"findes-ikke\" }".formatted(FROM), 400);
		assertTransferStatus("{ \"transferFrom\": \"findes-ikke\", \"transferTo\": \"%s\" }".formatted(TO), 400);
		assertTransferStatus("{ \"transferTo\": \"%s\" }".formatted(TO), 400);
		assertTransferStatus("{ \"transferFrom\": \"%s\" }".formatted(FROM), 400);
	}

	@Test
	public void anEmptyListTransfersNothing() throws Exception {
		final int task = createTask("Min opgave", FROM);
		flushAndClear();

		mockMvc.perform(post("/api/v1/responsibilities/transfer")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"transferFrom\": \"%s\", \"transferTo\": \"%s\", \"relatableIds\": [ ] }".formatted(FROM, TO)))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.transferred").isEmpty())
				.andExpect(jsonPath("$.skipped").isEmpty());
		flushAndClear();

		mockMvc.perform(get("/api/v1/tasks/{id}", task).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUsers[*].uuid", containsInAnyOrder(FROM)));
	}

	private int createTask(final String name, final String... responsible) throws Exception {
		final StringBuilder users = new StringBuilder();
		for (final String uuid : responsible) {
			users.append(users.isEmpty() ? "" : ", ").append("{ \"uuid\": \"").append(uuid).append("\" }");
		}
		return createResource("/api/v1/tasks", """
            { "name": "%s", "taskType": "TASK", "notifyResponsible": false, "responsibleUsers": [ %s ], "nextDeadline": "2026-12-31" }
            """.formatted(name, users));
	}

	private int createRegister(final String name, final String responsible) throws Exception {
		return createResource("/api/v1/registers", "{ \"name\": \"%s\", \"responsibleUsers\": [ { \"uuid\": \"%s\" } ] }".formatted(name, responsible));
	}

	private int createAssessment(final String name, final String responsible) throws Exception {
		return createResource("/api/v1/risk-assessments",
				"{ \"name\": \"%s\", \"type\": \"SCENARIO\", \"registered\": true, \"responsibleUser\": { \"uuid\": \"%s\" } }".formatted(name, responsible));
	}

	private int createResource(final String url, final String body) throws Exception {
		final String response = mockMvc.perform(post(url)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertTransferStatus(final String body, final int expected) throws Exception {
		mockMvc.perform(post("/api/v1/responsibilities/transfer")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().is(expected));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
