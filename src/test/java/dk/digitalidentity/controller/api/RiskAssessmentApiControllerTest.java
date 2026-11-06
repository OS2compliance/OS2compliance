package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.ThreatCatalogDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.RegisterService;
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

import static dk.digitalidentity.Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID;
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
 * Integration tests for {@link RiskAssessmentApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RiskAssessmentApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/risk-assessments";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";
	private static final String OU_UUID = "30000000-0000-0000-0000-000000000001";
	private static final String CATALOG = "test-catalog";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private OrganisationUnitDao organisationUnitDao;
	@Autowired
	private TagDao tagDao;
	@Autowired
	private ThreatCatalogDao threatCatalogDao;
	@Autowired
	private RegisterService registerService;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
		organisationUnitDao.save(OrganisationUnit.builder().uuid(OU_UUID).name("Enhed").active(true).build());
		final ThreatCatalog catalog = new ThreatCatalog();
		catalog.setIdentifier(CATALOG);
		catalog.setName("Testkatalog");
		catalog.setHidden(false);
		threatCatalogDao.save(catalog);
	}

	@Test
	public void canCreateAScenarioWithAllFields() throws Exception {
		final Tag tag = tagDao.save(Tag.builder().value("GDPR").build());

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Scenarie: nedetid",
                        "type": "SCENARIO",
                        "responsibleUser": { "uuid": "%s" },
                        "responsibleOu": { "uuid": "%s" },
                        "presentAtMeeting": [ { "uuid": "%s" } ],
                        "threatCatalogs": [ { "identifier": "%s" } ],
                        "registered": true,
                        "society": true,
                        "authenticity": true,
                        "comment": "En kommentar",
                        "tags": [ { "id": %d } ],
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """.formatted(USER_UUID, OU_UUID, USER_UUID, CATALOG, tag.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Scenarie: nedetid"))
				.andExpect(jsonPath("$.type").value("SCENARIO"))
				.andExpect(jsonPath("$.fromExternalSource").value(false))
				.andExpect(jsonPath("$.responsibleUser.uuid").value(USER_UUID))
				.andExpect(jsonPath("$.responsibleOu.uuid").value(OU_UUID))
				.andExpect(jsonPath("$.presentAtMeeting[0].uuid").value(USER_UUID))
				.andExpect(jsonPath("$.threatCatalogs[0].identifier").value(CATALOG))
				.andExpect(jsonPath("$.threatCatalogs[0].name").value("Testkatalog"))
				.andExpect(jsonPath("$.registered").value(true))
				.andExpect(jsonPath("$.organisation").value(false))
				.andExpect(jsonPath("$.society").value(true))
				.andExpect(jsonPath("$.authenticity").value(true))
				.andExpect(jsonPath("$.comment").value("En kommentar"))
				.andExpect(jsonPath("$.assessment").doesNotExist())
				.andExpect(jsonPath("$.tags[0].value").value("GDPR"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void aRegisterAssessmentShowsItsRegister() throws Exception {
		final Register register = createRegister("Min behandlingsaktivitet");
		flushAndClear();

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "Risiko for behandlingen", "type": "REGISTER", "register": { "id": %d }, "organisation": true }
                    """.formatted(register.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.register.id").value(register.getId().intValue()))
				.andExpect(jsonPath("$.register.name").value("Min behandlingsaktivitet"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.register.name").value("Min behandlingsaktivitet"));
	}

	@Test
	public void subjectMustFitTheType() throws Exception {
		final Register register = createRegister("Behandling");
		flushAndClear();

		assertCreateIsRejected("\"type\": \"ASSET\"");
		assertCreateIsRejected("\"type\": \"REGISTER\"");
		assertCreateIsRejected("\"type\": \"SUPPLIER\"");
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"register\": { \"id\": %d }".formatted(register.getId()));
		assertCreateIsRejected("\"type\": \"REGISTER\", \"register\": { \"id\": %d }, \"supplier\": { \"id\": 1 }".formatted(register.getId()));
		assertCreateIsRejected("\"type\": \"ASSET\", \"assets\": [ { \"id\": 999999999 } ]");
		assertCreateIsRejected("\"type\": \"REGISTER\", \"register\": { \"id\": 999999999 }");
		assertCreateIsRejected("\"type\": \"SUPPLIER\", \"supplier\": { \"id\": 999999999 }");
	}

	@Test
	public void atLeastOneAreaMustBeAssessed() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Uden områder\", \"type\": \"SCENARIO\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void createRequiresNameAndType() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"type\": \"SCENARIO\", \"registered\": true }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Uden type\", \"registered\": true }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void canCreateAnExternalRiskAssessment() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"type\": \"SCENARIO\", \"externalLink\": \"https://confluence/risiko\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.fromExternalSource").value(true))
				.andExpect(jsonPath("$.externalLink").value("https://confluence/risiko"));

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"type\": \"SCENARIO\", \"externalLink\": \"https://confluence/risiko\", \"threatCatalogs\": [ { \"identifier\": \"%s\" } ] }".formatted(CATALOG)))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void createRejectsUnknownReferences() throws Exception {
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"registered\": true, \"responsibleUser\": { \"uuid\": \"unknown\" }");
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"registered\": true, \"responsibleOu\": { \"uuid\": \"unknown\" }");
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"registered\": true, \"presentAtMeeting\": [ { \"uuid\": \"unknown\" } ]");
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"registered\": true, \"threatCatalogs\": [ { \"identifier\": \"unknown\" } ]");
		assertCreateIsRejected("\"type\": \"SCENARIO\", \"registered\": true, \"tags\": [ { \"id\": 999999999 } ]");
	}

	@Test
	public void theReturnedVersionCanBeUsedToUpdateAndTheSubjectIsReplaced() throws Exception {
		final Register first = createRegister("Første");
		final Register second = createRegister("Anden");
		flushAndClear();

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Gammelt navn", "type": "REGISTER", "register": { "id": %d }, "registered": true,
                        "responsibleUser": { "uuid": "%s" }, "threatCatalogs": [ { "identifier": "%s" } ]
                    }
                    """.formatted(first.getId(), USER_UUID, CATALOG)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		// The areas that are assessed cannot be changed, so the false values are ignored
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "version": %d, "name": "Nyt navn", "type": "REGISTER", "register": { "id": %d }, "registered": false, "comment": "Ny kommentar" }
                    """.formatted(version, second.getId())))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.register.name").value("Anden"))
				.andExpect(jsonPath("$.responsibleUser").doesNotExist())
				.andExpect(jsonPath("$.threatCatalogs").isEmpty())
				.andExpect(jsonPath("$.comment").value("Ny kommentar"))
				.andExpect(jsonPath("$.registered").value(true));
	}

	@Test
	public void theTypeCannotBeChanged() throws Exception {
		final int id = createScenario("Scenarie");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Scenarie\", \"type\": \"ASSET\", \"assets\": [ { \"id\": 1 } ] }".formatted(versionOf(id))))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final int id = createScenario("Scenarie");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": 999, \"name\": \"Gammel\", \"type\": \"SCENARIO\" }"))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void listContainsRiskAssessments() throws Exception {
		createScenario("Til listen");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Til listen')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesTheRiskAssessment() throws Exception {
		final int id = createScenario("Skal slettes");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownRiskAssessmentGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createScenario(final String name) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"" + name + "\", \"type\": \"SCENARIO\", \"registered\": true }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private int versionOf(final int id) throws Exception {
		final String response = mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.version");
	}

	private void assertCreateIsRejected(final String fields) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Risikovurdering\", \"registered\": true, " + fields + " }"))
				.andExpect(status().isBadRequest());
	}

	private Register createRegister(final String name) {
		final Register register = new Register();
		register.setName(name);
		// The status column is not nullable, so a register always needs one
		register.setStatus(choiceService.getValue(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		return registerService.save(register);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
