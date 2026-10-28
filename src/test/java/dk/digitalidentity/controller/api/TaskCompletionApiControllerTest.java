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
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link TaskCompletionApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class TaskCompletionApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/tasks";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";
	private static final String NO_ERROR = "control-result-no-error-123456";
	private static final String CRITICAL_ERROR = "control-result-critical-error-123456";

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
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
	}

	@Test
	public void aOneOffTaskCanBeCompletedOnce() throws Exception {
		final int id = createTask("TASK", "");
		flushAndClear();

		complete(id, """
            { "completedBy": { "uuid": "%s" }, "comment": "Gjort", "result": { "identifier": "%s" },
              "dateOfCompletion": "2026-11-02", "documentLink": "https://confluence/bevis" }
            """.formatted(USER_UUID, NO_ERROR), 204);
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}/logs", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].completed").value("2026-11-02"))
				.andExpect(jsonPath("$[0].deadline").value("2026-12-31"))
				.andExpect(jsonPath("$[0].comment").value("Gjort"))
				.andExpect(jsonPath("$[0].result.identifier").value(NO_ERROR))
				.andExpect(jsonPath("$[0].documentationLink").value("https://confluence/bevis"))
				.andExpect(jsonPath("$[0].completedByName").value("Anders Bording Carlsen"))
				.andExpect(jsonPath("$[0].completedByUserId").value("abc"));

		complete(id, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Igen\" }".formatted(USER_UUID), 400);
	}

	@Test
	public void aControlCanBeCompletedAgainAndGetsItsNextDeadline() throws Exception {
		final int id = createTask("CHECK", "\"repetition\": \"YEARLY\",");
		flushAndClear();

		complete(id, """
            { "completedBy": { "uuid": "%s" }, "comment": "Første gang", "result": { "identifier": "%s" }, "dateOfCompletion": "2026-12-01" }
            """.formatted(USER_UUID, NO_ERROR), 204);
		flushAndClear();
		final LocalDate afterFirst = nextDeadlineOf(id);
		assertTrue(afterFirst.isAfter(LocalDate.parse("2026-12-31")), "The deadline moves on, but is " + afterFirst);

		complete(id, """
            { "completedBy": { "uuid": "%s" }, "comment": "Anden gang", "nextDeadline": "2028-01-15", "dateOfCompletion": "2027-12-01" }
            """.formatted(USER_UUID), 204);
		flushAndClear();
		assertEquals(LocalDate.parse("2028-01-15"), nextDeadlineOf(id));

		mockMvc.perform(get(URL + "/{id}/logs", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].comment").value("Anden gang"))
				.andExpect(jsonPath("$[1].comment").value("Første gang"));
	}

	@Test
	public void aCommentIsRequiredUnlessNoErrorWasFound() throws Exception {
		final int noComment = createTask("TASK", "");
		final int withError = createTask("TASK", "");
		final int noResult = createTask("TASK", "");
		flushAndClear();

		complete(noResult, "{ \"completedBy\": { \"uuid\": \"%s\" } }".formatted(USER_UUID), 400);
		complete(withError, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"result\": { \"identifier\": \"%s\" } }".formatted(USER_UUID, CRITICAL_ERROR), 400);
		complete(withError, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \" \", \"result\": { \"identifier\": \"%s\" } }".formatted(USER_UUID, CRITICAL_ERROR), 400);
		complete(noComment, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"result\": { \"identifier\": \"%s\" } }".formatted(USER_UUID, NO_ERROR), 204);
		complete(withError, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Fejl fundet\", \"result\": { \"identifier\": \"%s\" } }".formatted(USER_UUID, CRITICAL_ERROR), 204);
	}

	@Test
	public void completeRejectsInvalidRequests() throws Exception {
		final int id = createTask("TASK", "");
		flushAndClear();

		complete(id, "{ \"comment\": \"Uden bruger\" }", 400);
		complete(id, "{ \"completedBy\": { \"uuid\": \"findes-ikke\" }, \"comment\": \"Ukendt bruger\" }", 400);
		complete(id, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Ukendt resultat\", \"result\": { \"identifier\": \"findes-ikke\" } }".formatted(USER_UUID), 400);
		complete(id, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Ukendt dokument\", \"documentId\": 999999999 }".formatted(USER_UUID), 400);
		complete(id, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Ukendt delopgave\", \"subTasksCompleted\": [ 999999999 ] }".formatted(USER_UUID), 400);
		complete(999999999, "{ \"completedBy\": { \"uuid\": \"%s\" }, \"comment\": \"Ukendt opgave\" }".formatted(USER_UUID), 404);
		mockMvc.perform(get(URL + "/{id}/logs", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		// Nothing was logged by the requests that were rejected
		mockMvc.perform(get(URL + "/{id}/logs", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
	}

	private int createTask(final String type, final String extraFields) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "API-test: afslutning", "taskType": "%s", %s "notifyResponsible": false,
                      "responsibleUsers": [ { "uuid": "%s" } ], "nextDeadline": "2026-12-31" }
                    """.formatted(type, extraFields, USER_UUID)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void complete(final int id, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/{id}/complete", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().is(expected));
	}

	private LocalDate nextDeadlineOf(final int id) throws Exception {
		final String response = mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return LocalDate.parse(JsonPath.read(response, "$.nextDeadline"));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
