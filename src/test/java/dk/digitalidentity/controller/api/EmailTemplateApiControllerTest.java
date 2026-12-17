package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.enums.EmailTemplateType;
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

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link EmailTemplateApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class EmailTemplateApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/email-templates";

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
	public void listHasATemplateForEveryType() throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(EmailTemplateType.values().length))
				.andExpect(jsonPath("$[0].type").value("RISK_REMINDER"))
				.andExpect(jsonPath("$[0].title").isNotEmpty())
				.andExpect(jsonPath("$[0].message").isNotEmpty())
				.andExpect(jsonPath("$[0].enabled").isBoolean());
	}

	@Test
	public void aTemplateShowsItsPlaceholders() throws Exception {
		mockMvc.perform(get(URL + "/{type}", "TASK_REMINDER").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.type").value("TASK_REMINDER"))
				.andExpect(jsonPath("$.description").value("Påmindelse om en opgaves deadline"))
				.andExpect(jsonPath("$.placeholders[?(@.placeholder == '{dage}')]").isNotEmpty())
				.andExpect(jsonPath("$.placeholders[?(@.placeholder == '{modtager}')]").isNotEmpty());
	}

	@Test
	public void canUpdateATemplate() throws Exception {
		mockMvc.perform(put(URL + "/{type}", "TASK_RESPONSIBLE")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "title": "API-test: ny opgave", "message": "<p>Kære {modtager}, du har fået {objekt}: {link}</p>", "enabled": false }
                    """))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{type}", "TASK_RESPONSIBLE").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("API-test: ny opgave"))
				.andExpect(jsonPath("$.message").value("<p>Kære {modtager}, du har fået {objekt}: {link}</p>"))
				.andExpect(jsonPath("$.enabled").value(false));

		mockMvc.perform(put(URL + "/{type}", "TASK_RESPONSIBLE")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"title\": \"API-test: igen\", \"message\": \"<p>Igen</p>\", \"enabled\": true }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{type}", "TASK_RESPONSIBLE").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("API-test: igen"))
				.andExpect(jsonPath("$.enabled").value(true));
	}

	@Test
	public void charactersTheDatabaseCannotStoreAreReplaced() throws Exception {
		mockMvc.perform(put(URL + "/{type}", "RISK_REMINDER")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"title\": \"Titel 😀\", \"message\": \"<p>Besked 😀</p>\", \"enabled\": true }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{type}", "RISK_REMINDER").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Titel \uFFFD"))
				.andExpect(jsonPath("$.message").value("<p>Besked \uFFFD</p>"));
	}

	@Test
	public void updateRejectsInvalidTemplates() throws Exception {
		assertUpdateIsRejected("TASK_REMINDER", "{ \"message\": \"<p>Uden titel</p>\", \"enabled\": true }");
		assertUpdateIsRejected("TASK_REMINDER", "{ \"title\": \" \", \"message\": \"<p>Tom titel</p>\", \"enabled\": true }");
		assertUpdateIsRejected("TASK_REMINDER", "{ \"title\": \"Uden besked\", \"enabled\": true }");
		assertUpdateIsRejected("TASK_REMINDER", "{ \"title\": \"Uden enabled\", \"message\": \"<p>Besked</p>\" }");
		assertUpdateIsRejected("FINDES_IKKE", "{ \"title\": \"Ukendt type\", \"message\": \"<p>Besked</p>\", \"enabled\": true }");
	}

	@Test
	public void unknownTypeIsRejected() throws Exception {
		mockMvc.perform(get(URL + "/{type}", "FINDES_IKKE").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	private void assertUpdateIsRejected(final String type, final String body) throws Exception {
		mockMvc.perform(put(URL + "/{type}", type)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
