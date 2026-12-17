package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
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

import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;

/**
 * Integration tests for creating, changing, deleting and moving the questions of {@link IncidentFieldApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class IncidentFieldWriteApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/incident-fields";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void canCreateAQuestionThatIsPlacedLast() throws Exception {
		final int first = createField("{ \"question\": \"Første\", \"type\": \"TEXT\" }");
		flushAndClear();

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "question": "Hvor alvorlig?", "type": "CHOICE_LIST", "indexColumnName": "Alvorlighed",
                      "definedList": [ "Lav", "Høj" ], "obligatoryAnswer": true }
                    """))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.question").value("Hvor alvorlig?"))
				.andExpect(jsonPath("$.type").value("CHOICE_LIST"))
				.andExpect(jsonPath("$.indexColumnName").value("Alvorlighed"))
				.andExpect(jsonPath("$.definedList[1]").value("Høj"))
				.andExpect(jsonPath("$.obligatoryAnswer").value(true));
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].question", containsInRelativeOrder("Første", "Hvor alvorlig?")));
		mockMvc.perform(get(URL + "/{id}", first).header("ApiKey", "dummy"))
				.andExpect(status().isOk());
	}

	@Test
	public void createRejectsInvalidQuestions() throws Exception {
		assertCreateIsRejected("{ \"type\": \"TEXT\" }");
		assertCreateIsRejected("{ \"question\": \" \", \"type\": \"TEXT\" }");
		assertCreateIsRejected("{ \"question\": \"Uden type\" }");
		assertCreateIsRejected("{ \"question\": \"Ukendt type\", \"type\": \"FOO\" }");
		assertCreateIsRejected("{ \"question\": \"Uden valgmuligheder\", \"type\": \"CHOICE_LIST\" }");
		assertCreateIsRejected("{ \"question\": \"Tom valgmulighed\", \"type\": \"CHOICE_LIST_MULTIPLE\", \"definedList\": [ \"Lav\", \" \" ] }");
	}

	@Test
	public void choicesAreOnlyKeptForChoiceListTypes() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Tekst\", \"type\": \"TEXT\", \"definedList\": [ \"Bliver ignoreret\" ] }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.definedList").isEmpty());
	}

	@Test
	public void updateReplacesTheQuestionButKeepsItsPlace() throws Exception {
		final int first = createField("{ \"question\": \"Første\", \"type\": \"TEXT\", \"indexColumnName\": \"Kolonne\", \"obligatoryAnswer\": true }");
		createField("{ \"question\": \"Anden\", \"type\": \"TEXT\" }");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", first)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Første (rettet)\", \"type\": \"MULTIPLE_PLACEHOLDER\" }".replace("MULTIPLE_PLACEHOLDER", "CHOICE_LIST_MULTIPLE").replace("\"type\"", "\"definedList\": [ \"A\", \"B\" ], \"type\"")))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", first).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.question").value("Første (rettet)"))
				.andExpect(jsonPath("$.type").value("CHOICE_LIST_MULTIPLE"))
				.andExpect(jsonPath("$.definedList[0]").value("A"))
				.andExpect(jsonPath("$.indexColumnName").doesNotExist())
				.andExpect(jsonPath("$.obligatoryAnswer").value(false));
		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andExpect(jsonPath("$[*].question", containsInRelativeOrder("Første (rettet)", "Anden")));
	}

	@Test
	public void updateRejectsInvalidQuestions() throws Exception {
		final int id = createField("{ \"question\": \"Spørgsmål\", \"type\": \"TEXT\" }");
		flushAndClear();

		assertUpdateStatus(id, "{ \"type\": \"TEXT\" }", 400);
		assertUpdateStatus(id, "{ \"question\": \"Valgliste uden valg\", \"type\": \"CHOICE_LIST\" }", 400);
		assertUpdateStatus(999999999, "{ \"question\": \"Ukendt\", \"type\": \"TEXT\" }", 404);
	}

	@Test
	public void deleteKeepsTheAnswersOfLoggedIncidents() throws Exception {
		final int id = createField("{ \"question\": \"Spørgsmål der slettes\", \"type\": \"TEXT\" }");
		flushAndClear();
		final String response = mockMvc.perform(post("/api/v1/incidents")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Hændelse\", \"draft\": true, \"responses\": [ { \"fieldId\": %d, \"answerText\": \"Et svar\" } ] }".formatted(id)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int incidentId = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/incidents/{id}", incidentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responses[?(@.question == 'Spørgsmål der slettes')].answerText").value(hasItem("Et svar")))
				.andExpect(jsonPath("$.responses[?(@.question == 'Spørgsmål der slettes')].fieldId").isEmpty());
	}

	@Test
	public void questionsCanBeMovedUpAndDown() throws Exception {
		final int a = createField("{ \"question\": \"A\", \"type\": \"TEXT\" }");
		final int b = createField("{ \"question\": \"B\", \"type\": \"TEXT\" }");
		final int c = createField("{ \"question\": \"C\", \"type\": \"TEXT\" }");
		flushAndClear();

		move(c, "move-up");
		assertOrder("A", "C", "B");
		move(a, "move-down");
		assertOrder("C", "A", "B");
		// The first cannot move up and the last cannot move down
		move(c, "move-up");
		move(b, "move-down");
		assertOrder("C", "A", "B");
		mockMvc.perform(post(URL + "/{id}/move-up", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(post(URL + "/{id}/move-down", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createField(final String body) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertCreateIsRejected(final String body) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	private void assertUpdateStatus(final int id, final String body, final int expected) throws Exception {
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void move(final int id, final String direction) throws Exception {
		mockMvc.perform(post(URL + "/{id}/" + direction, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void assertOrder(final String first, final String second, final String third) throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].question", containsInRelativeOrder(first, second, third)));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
