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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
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
 * Integration tests for {@link DpiaTemplateApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class DpiaTemplateApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/dpia-template";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private DPIATemplateSectionService sectionService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void listsTheSectionsInOrderWithTheirQuestionsThatAreNotDeleted() throws Exception {
		final DPIATemplateSection second = createSection("test-dpia-b", "Anden sektion", 5001L, false);
		final DPIATemplateSection first = createSection("test-dpia-a", "Første sektion", 5000L, true);
		createQuestion(first, "Q1", 1L, false);
		createQuestion(first, "Q2", 2L, false);
		createQuestion(first, "Slettet", 3L, true);
		flushAndClear();

		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].heading", containsInRelativeOrder("Første sektion", "Anden sektion")))
				.andExpect(jsonPath("$[?(@.id == " + first.getId() + ")].canOptOut").value(hasItem(true)))
				.andExpect(jsonPath("$[?(@.id == " + first.getId() + ")].questions[*].question", contains("Q1", "Q2")))
				.andExpect(jsonPath("$[?(@.id == " + second.getId() + ")].questions[*].question").isEmpty());
	}

	@Test
	public void aNewQuestionIsPlacedLastAndItsInstructionsAreCleaned() throws Exception {
		final DPIATemplateSection section = createSection("test-dpia-create", "Sektion", 5000L, false);
		final DPIATemplateSection empty = createSection("test-dpia-empty", "Tom sektion", 5001L, false);
		createQuestion(section, "Eksisterende", 1L, false);
		createQuestion(section, "Slettet", 3L, true);
		flushAndClear();

		final String response = mockMvc.perform(post(URL + "/sections/{sectionId}/questions", section.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Nyt spørgsmål\", \"instructions\": \"<p>Skriv <b>kort</b></p>\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id", greaterThan(0)))
				.andExpect(jsonPath("$.question").value("Nyt spørgsmål"))
				.andExpect(jsonPath("$.instructions", containsString("kort")))
				.andExpect(jsonPath("$.sortKey").value(4))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int newQuestionId = JsonPath.read(response, "$.id");

		mockMvc.perform(post(URL + "/sections/{sectionId}/questions", empty.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Første i tom sektion\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.sortKey").value(1))
				.andExpect(jsonPath("$.instructions").doesNotExist());
		flushAndClear();

		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + section.getId() + ")].questions[*].question", contains("Eksisterende", "Nyt spørgsmål")))
				.andExpect(jsonPath("$[?(@.id == " + section.getId() + ")].questions[1].id").value(hasItem(newQuestionId)));
	}

	@Test
	public void createQuestionRejectsInvalidQuestions() throws Exception {
		final DPIATemplateSection section = createSection("test-dpia-invalid", "Sektion", 5000L, false);
		flushAndClear();

		assertCreateQuestionStatus(section.getId(), "{ \"instructions\": \"Uden spørgsmål\" }", 400);
		assertCreateQuestionStatus(section.getId(), "{ \"question\": \" \" }", 400);
		assertCreateQuestionStatus(999999999L, "{ \"question\": \"Ukendt sektion\" }", 404);
	}

	@Test
	public void aQuestionCanBeChangedAndMovedToAnotherSection() throws Exception {
		final DPIATemplateSection first = createSection("test-dpia-from", "Fra", 5000L, false);
		final DPIATemplateSection second = createSection("test-dpia-to", "Til", 5001L, false);
		final DPIATemplateQuestion question = createQuestion(first, "Gammelt spørgsmål", 1L, false);
		createQuestion(second, "Allerede i sektionen", 7L, false);
		flushAndClear();

		mockMvc.perform(put(URL + "/questions/{questionId}", question.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Nyt spørgsmål\", \"instructions\": \"<p>Nye instruktioner</p>\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + first.getId() + ")].questions[*].question", contains("Nyt spørgsmål")));

		mockMvc.perform(put(URL + "/questions/{questionId}", question.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Nyt spørgsmål\", \"sectionId\": %d }".formatted(second.getId())))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + first.getId() + ")].questions[*].question").isEmpty())
				.andExpect(jsonPath("$[?(@.id == " + second.getId() + ")].questions[*].question", contains("Allerede i sektionen", "Nyt spørgsmål")))
				.andExpect(jsonPath("$[?(@.id == " + second.getId() + ")].questions[1].instructions").isEmpty());

		mockMvc.perform(put(URL + "/questions/{questionId}", question.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"X\", \"sectionId\": 999999999 }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/questions/{questionId}", question.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"instructions\": \"Uden spørgsmål\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/questions/{questionId}", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"question\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void aDeletedQuestionIsHiddenAndCannotBeFoundAgain() throws Exception {
		final DPIATemplateSection section = createSection("test-dpia-delete", "Sektion", 5000L, false);
		final DPIATemplateQuestion question = createQuestion(section, "Skal slettes", 1L, false);
		createQuestion(section, "Bliver", 2L, false);
		flushAndClear();

		mockMvc.perform(delete(URL + "/questions/{questionId}", question.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + section.getId() + ")].questions[*].question", contains("Bliver")));
		mockMvc.perform(delete(URL + "/questions/{questionId}", question.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/questions/{questionId}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void questionsCanBeMovedWithinTheirSection() throws Exception {
		final DPIATemplateSection section = createSection("test-dpia-move", "Sektion", 5000L, false);
		final DPIATemplateQuestion a = createQuestion(section, "A", 1L, false);
		final DPIATemplateQuestion b = createQuestion(section, "B", 2L, false);
		final DPIATemplateQuestion c = createQuestion(section, "C", 3L, false);
		flushAndClear();

		moveQuestion(c.getId(), "move-up");
		assertQuestionOrder(section.getId(), "A", "C", "B");
		moveQuestion(a.getId(), "move-down");
		assertQuestionOrder(section.getId(), "C", "A", "B");
		// The first cannot move up and the last cannot move down
		moveQuestion(c.getId(), "move-up");
		moveQuestion(b.getId(), "move-down");
		assertQuestionOrder(section.getId(), "C", "A", "B");
		mockMvc.perform(post(URL + "/questions/{questionId}/move-up", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void sectionsCanBeMovedUpAndDown() throws Exception {
		final DPIATemplateSection a = createSection("test-dpia-sa", "Sektion A", 5000L, false);
		createSection("test-dpia-sb", "Sektion B", 5001L, false);
		final DPIATemplateSection c = createSection("test-dpia-sc", "Sektion C", 5002L, false);
		flushAndClear();

		moveSection(c.getId(), "move-up");
		assertSectionOrder("Sektion A", "Sektion C", "Sektion B");
		moveSection(a.getId(), "move-down");
		assertSectionOrder("Sektion C", "Sektion A", "Sektion B");
		mockMvc.perform(post(URL + "/sections/{sectionId}/move-down", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void onlySectionsThatCanBeOptedOutOfCanBeOptedOutOf() throws Exception {
		final DPIATemplateSection optional = createSection("test-dpia-optional", "Valgfri", 5000L, true);
		final DPIATemplateSection required = createSection("test-dpia-required", "Påkrævet", 5001L, false);
		flushAndClear();

		mockMvc.perform(put(URL + "/sections/{sectionId}/opt-out", optional.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hasOptedOut\": true }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + optional.getId() + ")].hasOptedOut").value(hasItem(true)));

		mockMvc.perform(put(URL + "/sections/{sectionId}/opt-out", optional.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hasOptedOut\": false }"))
				.andDo(print()).andExpect(status().isNoContent());
		mockMvc.perform(put(URL + "/sections/{sectionId}/opt-out", required.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hasOptedOut\": true }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/sections/{sectionId}/opt-out", optional.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/sections/{sectionId}/opt-out", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hasOptedOut\": false }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private DPIATemplateSection createSection(final String identifier, final String heading, final long sortKey, final boolean canOptOut) {
		final DPIATemplateSection section = new DPIATemplateSection();
		section.setIdentifier(identifier);
		section.setHeading(heading);
		section.setSortKey(sortKey);
		section.setCanOptOut(canOptOut);
		sectionService.save(section);
		entityManager.flush();
		return section;
	}

	private DPIATemplateQuestion createQuestion(final DPIATemplateSection section, final String text, final long sortKey, final boolean deleted) {
		final DPIATemplateQuestion question = new DPIATemplateQuestion();
		question.setDpiaTemplateSection(section);
		question.setQuestion(text);
		question.setSortKey(sortKey);
		question.setDeleted(deleted);
		section.getDpiaTemplateQuestions().add(question);
		// The section is managed, so flushing saves this very question. Saving the section would save a copy
		entityManager.flush();
		return question;
	}

	private void moveQuestion(final long id, final String direction) throws Exception {
		mockMvc.perform(post(URL + "/questions/{questionId}/" + direction, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void moveSection(final long id, final String direction) throws Exception {
		mockMvc.perform(post(URL + "/sections/{sectionId}/" + direction, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void assertQuestionOrder(final long sectionId, final String first, final String second, final String third) throws Exception {
		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + sectionId + ")].questions[*].question", contains(first, second, third)));
	}

	private void assertSectionOrder(final String first, final String second, final String third) throws Exception {
		mockMvc.perform(get(URL + "/sections").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].heading", containsInRelativeOrder(first, second, third)));
	}

	private void assertCreateQuestionStatus(final long sectionId, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/sections/{sectionId}/questions", sectionId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
