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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link TagApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class TagApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/tags";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";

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
	}

	@Test
	public void canCreateATag() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: tag\", \"color\": \"BLUE\", \"yearWheel\": true }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.value").value("API-test: tag"))
				.andExpect(jsonPath("$.color").value("BLUE"))
				.andExpect(jsonPath("$.colorHexCode").value("#0d6efd"))
				.andExpect(jsonPath("$.yearWheel").value(true));
	}

	@Test
	public void colourDefaultsToGrey() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: uden farve\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.color").value("GREY"))
				.andExpect(jsonPath("$.yearWheel").value(false));
	}

	@Test
	public void createRejectsInvalidTags() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"color\": \"BLUE\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \" \" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: ugyldig farve\", \"color\": \"FOO\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void theValueHasToBeUnique() throws Exception {
		final int id = createTag("API-test: unik");
		createTag("API-test: anden");
		flushAndClear();

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: unik\" }"))
				.andDo(print()).andExpect(status().isConflict());

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: anden\" }"))
				.andDo(print()).andExpect(status().isConflict());

		// A tag can keep its own value
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: unik\", \"color\": \"RED\" }"))
				.andDo(print()).andExpect(status().isNoContent());
	}

	@Test
	public void updateReplacesTheTag() throws Exception {
		final int id = createTag("API-test: gammel");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: ny\", \"color\": \"GREEN\", \"yearWheel\": true }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.value").value("API-test: ny"))
				.andExpect(jsonPath("$.color").value("GREEN"))
				.andExpect(jsonPath("$.yearWheel").value(true));

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: ny\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.color").value("GREY"))
				.andExpect(jsonPath("$.yearWheel").value(false));
	}

	@Test
	public void listContainsTags() throws Exception {
		createTag("API-test: til listen");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.value == 'API-test: til listen')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesTheTagFromEverythingThatHasIt() throws Exception {
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
		final int tagId = createTag("API-test: i brug");
		final String response = mockMvc.perform(post("/api/v1/tasks")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "API-test: opgave med tag", "taskType": "TASK", "notifyResponsible": false,
                      "responsibleUsers": [ { "uuid": "%s" } ], "nextDeadline": "2026-12-31", "tags": [ { "id": %d } ] }
                    """.formatted(USER_UUID, tagId)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tags[0].id").value(tagId))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int taskId = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", tagId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", tagId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/tasks/{id}", taskId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.tags").isEmpty());
	}

	@Test
	public void unknownTagGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(put(URL + "/{id}", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"API-test: ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createTag(final String value) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"value\": \"" + value + "\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
