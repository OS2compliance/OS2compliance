package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.IncidentField;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.IncidentType;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.IncidentService;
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
import java.util.List;
import java.util.Optional;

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
 * Integration tests for {@link IncidentApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class IncidentApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/incidents";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";
	private static final String OU_UUID = "30000000-0000-0000-0000-000000000001";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private IncidentService incidentService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private OrganisationUnitDao organisationUnitDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
		organisationUnitDao.save(OrganisationUnit.builder().uuid(OU_UUID).name("Enhed").active(true).build());
	}

	@Test
	public void createFillsInTheAnswersAndTheReturnedVersionCanBeUsedToUpdate() throws Exception {
		final IncidentField text = createField(IncidentType.TEXT, "Hvad skete der?", true, null);
		final IncidentField date = createField(IncidentType.DATE, "Hvornår skete det?", false, null);
		final IncidentField users = createField(IncidentType.USERS, "Hvem var involveret?", false, null);
		final IncidentField organisation = createField(IncidentType.ORGANIZATION, "Hvilken enhed?", false, null);
		final IncidentField severity = createField(IncidentType.CHOICE_LIST, "Hvor alvorlig?", false, List.of("Lav", "Høj"));
		final IncidentField affected = createField(IncidentType.CHOICE_LIST_MULTIPLE, "Hvad blev berørt?", false, List.of("Mail", "Filer", "Web"));
		final IncidentField link = createField(IncidentType.LINK, "Link til sagen", false, null);
		flushAndClear();

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Datalæk",
                        "responses": [
                            { "fieldId": %d, "answerText": "En mail røg til den forkerte" },
                            { "fieldId": %d, "answerDate": "2026-10-01" },
                            { "fieldId": %d, "answerElements": [ "%s" ] },
                            { "fieldId": %d, "answerElements": [ "%s" ] },
                            { "fieldId": %d, "answerChoices": [ "Høj" ] },
                            { "fieldId": %d, "answerChoices": [ "Mail", "Web" ] },
                            { "fieldId": %d, "answerText": "https://confluence/incident" }
                        ]
                    }
                    """.formatted(text.getId(), date.getId(), users.getId(), USER_UUID, organisation.getId(), OU_UUID,
								severity.getId(), affected.getId(), link.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Datalæk"))
				.andExpect(jsonPath("$.draft").value(false))
				.andExpect(jsonPath(answerPath(text, "answerText")).value(hasItem("En mail røg til den forkerte")))
				.andExpect(jsonPath(answerPath(date, "answerDate")).value(hasItem("2026-10-01")))
				.andExpect(jsonPath(answerPath(users, "answerElements[0]")).value(hasItem(USER_UUID)))
				.andExpect(jsonPath(answerPath(organisation, "answerElements[0]")).value(hasItem(OU_UUID)))
				.andExpect(jsonPath(answerPath(severity, "answerChoices[0]")).value(hasItem("Høj")))
				.andExpect(jsonPath(answerPath(affected, "answerChoices[1]")).value(hasItem("Web")))
				.andExpect(jsonPath(answerPath(link, "answerText")).value(hasItem("https://confluence/incident")))
				.andExpect(jsonPath(answerPath(text, "question")).value(hasItem("Hvad skete der?")))
				.andExpect(jsonPath(answerPath(text, "type")).value(hasItem("TEXT")))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		// The version of the response is enough to update, and the answers that are left out are cleared
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "version": %d,
                        "name": "Datalæk (rettet)",
                        "responses": [ { "fieldId": %d, "answerText": "Rettet beskrivelse" } ]
                    }
                    """.formatted(version, text.getId())))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Datalæk (rettet)"))
				.andExpect(jsonPath(answerPath(text, "answerText")).value(hasItem("Rettet beskrivelse")))
				.andExpect(jsonPath(answerPath(date, "answerDate")).isEmpty())
				.andExpect(jsonPath(answerPath(users, "answerElements[0]")).isEmpty())
				.andExpect(jsonPath(answerPath(severity, "answerChoices[0]")).isEmpty());
	}

	@Test
	public void obligatoryQuestionsMustBeAnsweredUnlessTheIncidentIsADraft() throws Exception {
		createField(IncidentType.TEXT, "Obligatorisk", true, null);
		flushAndClear();

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Uden svar\" }"))
				.andDo(print()).andExpect(status().isBadRequest());

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Kladde\", \"draft\": true }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.draft").value(true));
	}

	@Test
	public void createRequiresName() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"draft\": true }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void answersMustFitTheQuestion() throws Exception {
		final IncidentField text = createField(IncidentType.TEXT, "Tekst", false, null);
		final IncidentField user = createField(IncidentType.USER, "Bruger", false, null);
		final IncidentField severity = createField(IncidentType.CHOICE_LIST, "Alvorlighed", false, List.of("Lav", "Høj"));
		flushAndClear();

		assertCreateIsRejected(answer(text, "\"answerDate\": \"2026-10-01\""));
		assertCreateIsRejected(answer(text, "\"answerChoices\": [ \"Lav\" ]"));
		assertCreateIsRejected(answer(user, "\"answerText\": \"Anders\""));
		assertCreateIsRejected(answer(user, "\"answerElements\": [ \"%s\", \"%s\" ]".formatted(USER_UUID, USER_UUID + "-2")));
		assertCreateIsRejected(answer(severity, "\"answerChoices\": [ \"Ukendt\" ]"));
		assertCreateIsRejected(answer(severity, "\"answerChoices\": [ \"Lav\", \"Høj\" ]"));
	}

	@Test
	public void referencesMustExist() throws Exception {
		final IncidentField user = createField(IncidentType.USER, "Bruger", false, null);
		final IncidentField organisation = createField(IncidentType.ORGANIZATION, "Enhed", false, null);
		final IncidentField asset = createField(IncidentType.ASSET, "Aktiv", false, null);
		final IncidentField supplier = createField(IncidentType.SUPPLIER, "Leverandør", false, null);
		flushAndClear();

		assertCreateIsRejected(answer(user, "\"answerElements\": [ \"unknown\" ]"));
		assertCreateIsRejected(answer(organisation, "\"answerElements\": [ \"unknown\" ]"));
		assertCreateIsRejected(answer(asset, "\"answerElements\": [ \"999999999\" ]"));
		assertCreateIsRejected(answer(asset, "\"answerElements\": [ \"not-a-number\" ]"));
		assertCreateIsRejected(answer(supplier, "\"answerElements\": [ \"999999999\" ]"));
	}

	@Test
	public void fieldIdMustExistAndOnlyBeAnsweredOnce() throws Exception {
		final IncidentField text = createField(IncidentType.TEXT, "Tekst", false, null);
		flushAndClear();

		assertCreateIsRejected("{ \"fieldId\": 999999999, \"answerText\": \"Ukendt spørgsmål\" }");
		assertCreateIsRejected(answer(text, "\"answerText\": \"Første\"") + ", " + answer(text, "\"answerText\": \"Anden\""));
		assertCreateIsRejected("{ \"answerText\": \"Uden fieldId\" }");
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final int id = createDraftIncident();
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": 999, \"name\": \"Gammel\", \"draft\": true }"))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void listContainsIncidents() throws Exception {
		createDraftIncident();
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Kladde')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesTheIncident() throws Exception {
		final int id = createDraftIncident();
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownIncidentGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createDraftIncident() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Kladde\", \"draft\": true }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertCreateIsRejected(final String responses) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Hændelse\", \"draft\": true, \"responses\": [ " + responses + " ] }"))
				.andExpect(status().isBadRequest());
	}

	private static String answer(final IncidentField field, final String answerAttribute) {
		return "{ \"fieldId\": " + field.getId() + ", " + answerAttribute + " }";
	}

	private static String answerPath(final IncidentField field, final String attribute) {
		return "$.responses[?(@.fieldId == " + field.getId() + ")]." + attribute;
	}

	private IncidentField createField(final IncidentType type, final String question, final boolean obligatory, final List<String> definedList) {
		final IncidentField field = new IncidentField();
		field.setIncidentType(type);
		field.setQuestion(question);
		field.setSortKey(incidentService.nextIncidentFieldSortKey());
		field.setObligatoryAnswer(obligatory);
		field.setDefinedList(definedList);
		return incidentService.save(field);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
