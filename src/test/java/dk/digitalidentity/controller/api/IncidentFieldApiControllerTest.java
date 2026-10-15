package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.IncidentField;
import dk.digitalidentity.model.entity.enums.IncidentType;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.IncidentService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link IncidentFieldApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class IncidentFieldApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/incident-fields";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private IncidentService incidentService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void listsTheQuestionsInFormOrder() throws Exception {
		createField(IncidentType.TEXT, "Første spørgsmål", null);
		createField(IncidentType.CHOICE_LIST, "Andet spørgsmål", List.of("Lav", "Høj"));
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].question", containsInRelativeOrder("Første spørgsmål", "Andet spørgsmål")))
				.andExpect(jsonPath("$[?(@.question == 'Andet spørgsmål')].type").value("CHOICE_LIST"))
				.andExpect(jsonPath("$[?(@.question == 'Andet spørgsmål')].definedList[0]").value("Lav"));
	}

	@Test
	public void canFetchASingleQuestion() throws Exception {
		final IncidentField field = createField(IncidentType.DATE, "Hvornår skete det?", null);
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", field.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.question").value("Hvornår skete det?"))
				.andExpect(jsonPath("$.type").value("DATE"))
				.andExpect(jsonPath("$.obligatoryAnswer").value(false));
	}

	@Test
	public void unknownQuestionGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private IncidentField createField(final IncidentType type, final String question, final List<String> definedList) {
		final IncidentField field = new IncidentField();
		field.setIncidentType(type);
		field.setQuestion(question);
		field.setSortKey(incidentService.nextIncidentFieldSortKey());
		field.setDefinedList(definedList);
		return incidentService.save(field);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
