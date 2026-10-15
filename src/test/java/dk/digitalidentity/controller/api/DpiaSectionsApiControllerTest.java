package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.DPIATemplateSectionService;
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

import static org.hamcrest.Matchers.containsString;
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
 * Integration tests for {@link DpiaSectionsApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class DpiaSectionsApiControllerTest extends BaseIntegrationTest {
	private static final String DPIAS_URL = "/api/v1/dpias";
	private static final String URL = "/api/v1/dpias/{id}/sections";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private DPIATemplateSectionService templateSectionService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void readListsTheSectionsWithTheirActiveQuestions() throws Exception {
		final DPIATemplateSection section = createSection("test-section-a", "Indledning", 1000L, 2);
		final int dpiaId = createDpia();
		flushAndClear();

		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath(sectionPath(section, "heading")).value(hasItem("Indledning")))
				.andExpect(jsonPath(sectionPath(section, "selected")).value(hasItem(false)))
				.andExpect(jsonPath(sectionPath(section, "answers.length()")).value(hasItem(1)))
				.andExpect(jsonPath(sectionPath(section, "answers[0].question")).value(hasItem("Spørgsmål 1")));
	}

	@Test
	public void canSelectASectionAndAnswerItsQuestions() throws Exception {
		final DPIATemplateSection section = createSection("test-section-a", "Indledning", 1000L, 1);
		final int dpiaId = createDpia();
		flushAndClear();
		final long questionId = section.getDpiaTemplateQuestions().getFirst().getId();

		mockMvc.perform(put(URL, dpiaId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "sections": [ { "sectionId": %d, "selected": true, "answers": [ { "questionId": %d, "response": "<p>Mit svar</p>" } ] } ] }
                    """.formatted(section.getId(), questionId)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath(sectionPath(section, "selected")).value(hasItem(true)))
				.andExpect(jsonPath(sectionPath(section, "answers[0].response")).value(hasItem(containsString("Mit svar"))));
	}

	@Test
	public void sectionsThatAreLeftOutAreUnchangedAndAnEmptyResponseRemovesTheAnswer() throws Exception {
		final DPIATemplateSection sectionA = createSection("test-section-a", "Første", 1000L, 1);
		final DPIATemplateSection sectionB = createSection("test-section-b", "Anden", 1001L, 1);
		final int dpiaId = createDpia();
		flushAndClear();
		final long questionA = sectionA.getDpiaTemplateQuestions().getFirst().getId();

		putSections(dpiaId, """
            { "sections": [ { "sectionId": %d, "selected": true, "answers": [ { "questionId": %d, "response": "Svar A" } ] } ] }
            """.formatted(sectionA.getId(), questionA));
		flushAndClear();
		putSections(dpiaId, """
            { "sections": [ { "sectionId": %d, "selected": true } ] }
            """.formatted(sectionB.getId()));
		flushAndClear();

		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath(sectionPath(sectionA, "selected")).value(hasItem(true)))
				.andExpect(jsonPath(sectionPath(sectionA, "answers[0].response")).value(hasItem(containsString("Svar A"))))
				.andExpect(jsonPath(sectionPath(sectionB, "selected")).value(hasItem(true)));

		putSections(dpiaId, """
            { "sections": [ { "sectionId": %d, "answers": [ { "questionId": %d, "response": "" } ] } ] }
            """.formatted(sectionA.getId(), questionA));
		flushAndClear();

		mockMvc.perform(get(URL, dpiaId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath(sectionPath(sectionA, "selected")).value(hasItem(true)))
				.andExpect(jsonPath(sectionPath(sectionA, "answers[0].response")).isEmpty());
	}

	@Test
	public void updateRejectsUnknownSectionsAndQuestions() throws Exception {
		final DPIATemplateSection section = createSection("test-section-a", "Første", 1000L, 2);
		final DPIATemplateSection other = createSection("test-section-b", "Anden", 1001L, 1);
		final int dpiaId = createDpia();
		flushAndClear();
		final long question = section.getDpiaTemplateQuestions().getFirst().getId();
		final long deletedQuestion = section.getDpiaTemplateQuestions().getLast().getId();
		final long questionOfOtherSection = other.getDpiaTemplateQuestions().getFirst().getId();

		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": 999999999 } ] }");
		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": %d }, { \"sectionId\": %d } ] }".formatted(section.getId(), section.getId()));
		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": %d, \"answers\": [ { \"questionId\": 999999999 } ] } ] }".formatted(section.getId()));
		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": %d, \"answers\": [ { \"questionId\": %d } ] } ] }".formatted(section.getId(), deletedQuestion));
		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": %d, \"answers\": [ { \"questionId\": %d } ] } ] }".formatted(section.getId(), questionOfOtherSection));
		assertUpdateIsRejected(dpiaId, "{ \"sections\": [ { \"sectionId\": %d, \"answers\": [ { \"questionId\": %d }, { \"questionId\": %d } ] } ] }".formatted(section.getId(), question, question));
	}

	@Test
	public void externalDpiasHaveNoSections() throws Exception {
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

	private void putSections(final int dpiaId, final String body) throws Exception {
		mockMvc.perform(put(URL, dpiaId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().isNoContent());
	}

	private void assertUpdateIsRejected(final int dpiaId, final String body) throws Exception {
		mockMvc.perform(put(URL, dpiaId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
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

	// A section with the given number of questions where the last one is deleted when there is more than one
	private DPIATemplateSection createSection(final String identifier, final String heading, final long sortKey, final int questions) {
		final DPIATemplateSection section = new DPIATemplateSection();
		section.setIdentifier(identifier);
		section.setHeading(heading);
		section.setSortKey(sortKey);
		section.setCanOptOut(true);
		for (int i = 1; i <= questions; i++) {
			final DPIATemplateQuestion question = new DPIATemplateQuestion();
			question.setDpiaTemplateSection(section);
			question.setQuestion("Spørgsmål " + i);
			question.setSortKey((long) i);
			question.setDeleted(questions > 1 && i == questions);
			section.getDpiaTemplateQuestions().add(question);
		}
		templateSectionService.save(section);
		entityManager.flush();
		return section;
	}

	private static String sectionPath(final DPIATemplateSection section, final String attribute) {
		return "$.sections[?(@.sectionId == " + section.getId() + ")]." + attribute;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
