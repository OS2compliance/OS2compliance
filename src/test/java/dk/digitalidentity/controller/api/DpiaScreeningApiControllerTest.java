package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceDPIADao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ChoiceDPIA;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.ChoiceService;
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

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link DpiaScreeningApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class DpiaScreeningApiControllerTest extends BaseIntegrationTest {
	private static final String DPIAS_URL = "/api/v1/dpias";
	private static final String URL = "/api/v1/dpias/{id}/screening";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private ChoiceDPIADao choiceDPIADao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void readListsTheQuestionsWithTheirPossibleAnswers() throws Exception {
		createQuestion("test-question-a", "Kategori A");
		final int dpiaId = createDpia();
		flushAndClear();

		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.conclusion").value("GREY"))
				.andExpect(jsonPath(answerPath("test-question-a", "question")).value(hasItem("Spørgsmål test-question-a")))
				.andExpect(jsonPath(answerPath("test-question-a", "category")).value(hasItem("Kategori A")))
				.andExpect(jsonPath(answerPath("test-question-a", "possibleAnswers[0].identifier")).value(hasItem("dpia-no")))
				.andExpect(jsonPath(answerPath("test-question-a", "answer")).isEmpty());
	}

	@Test
	public void theConclusionIsCalculatedFromTheAnswers() throws Exception {
		createQuestion("test-question-a", "Kategori A");
		createQuestion("test-question-b", "Kategori B");
		final int dpiaId = createDpia();
		flushAndClear();

		// A risk in one category is yellow
		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-yes\" }");
		assertConclusion(dpiaId, "YELLOW");

		// Risks in more than one category are red
		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-yes\" }, { \"choiceIdentifier\": \"test-question-b\", \"answer\": \"dpia-yes\" }");
		assertConclusion(dpiaId, "RED");

		// Only answers without a risk is green
		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-no\" }");
		assertConclusion(dpiaId, "GREEN");

		// No answers is grey, and an empty answer is the same as none
		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"\" }");
		assertConclusion(dpiaId, "GREY");
	}

	@Test
	public void answersAreReplacedAndShownAgain() throws Exception {
		createQuestion("test-question-a", "Kategori A");
		createQuestion("test-question-b", "Kategori B");
		final int dpiaId = createDpia();
		flushAndClear();

		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-yes\" }, { \"choiceIdentifier\": \"test-question-b\", \"answer\": \"dpia-no\" }");
		putAnswers(dpiaId, "{ \"choiceIdentifier\": \"test-question-b\", \"answer\": \"dpia-yes\" }");

		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath(answerPath("test-question-a", "answer")).isEmpty())
				.andExpect(jsonPath(answerPath("test-question-b", "answer")).value(hasItem("dpia-yes")));
	}

	@Test
	public void updateRejectsUnknownQuestionsAnswersAndDuplicates() throws Exception {
		createQuestion("test-question-a", "Kategori A");
		final int dpiaId = createDpia();
		flushAndClear();

		assertUpdateIsRejected(dpiaId, "{ \"choiceIdentifier\": \"unknown\", \"answer\": \"dpia-yes\" }");
		assertUpdateIsRejected(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"unknown\" }");
		assertUpdateIsRejected(dpiaId, "{ \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-yes\" }, { \"choiceIdentifier\": \"test-question-a\", \"answer\": \"dpia-no\" }");
		assertUpdateIsRejected(dpiaId, "{ \"answer\": \"dpia-yes\" }");
	}

	@Test
	public void externalDpiasHaveNoScreening() throws Exception {
		final String response = mockMvc.perform(post(DPIAS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"externalLink\": \"https://confluence/dpia\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(put(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownDpiaGivesNotFound() throws Exception {
		mockMvc.perform(get(URL, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private void putAnswers(final int dpiaId, final String answers) throws Exception {
		mockMvc.perform(put(URL, dpiaId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"answers\": [ " + answers + " ] }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void assertConclusion(final int dpiaId, final String conclusion) throws Exception {
		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.conclusion").value(conclusion));
	}

	private void assertUpdateIsRejected(final int dpiaId, final String answers) throws Exception {
		mockMvc.perform(put(URL, dpiaId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"answers\": [ " + answers + " ] }"))
				.andExpect(status().isBadRequest());
	}

	private int createDpia() throws Exception {
		final String response = mockMvc.perform(post(DPIAS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Konsekvensanalyse\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	// A screening question with a yes and a no answer, like the real ones
	private ChoiceDPIA createQuestion(final String identifier, final String category) {
		final ChoiceDPIA choice = new ChoiceDPIA();
		choice.setIdentifier(identifier);
		choice.setName("Spørgsmål " + identifier);
		choice.setCategory(category);
		// Both columns are not nullable in the database
		choice.setAuthorization("test");
		choice.setMultiSelect(false);
		choice.getValues().add(choiceValue("dpia-yes"));
		choice.getValues().add(choiceValue("dpia-no"));
		return choiceDPIADao.save(choice);
	}

	private ChoiceValue choiceValue(final String identifier) {
		return choiceService.getValue(identifier)
				.orElseGet(() -> choiceValueDao.save(ChoiceValue.builder().identifier(identifier).caption(identifier).build()));
	}

	private static String answerPath(final String choiceIdentifier, final String attribute) {
		return "$.answers[?(@.choiceIdentifier == '" + choiceIdentifier + "')]." + attribute;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
