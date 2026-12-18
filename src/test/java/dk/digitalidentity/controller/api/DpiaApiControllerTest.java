package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Tag;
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
 * Integration tests for {@link DpiaApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class DpiaApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/dpias";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";
	private static final String OU_UUID = "30000000-0000-0000-0000-000000000001";
	private static final String QUALITY_CHECK_LIST = "dpia-quality-checklist";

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
	private ChoiceListDao choiceListDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
		organisationUnitDao.save(OrganisationUnit.builder().uuid(OU_UUID).name("Enhed").active(true).build());
	}

	@Test
	public void canCreateAnInternalDpia() throws Exception {
		final Tag tag = tagDao.save(Tag.builder().value("GDPR").build());
		final String qualityCheck = createQualityCheck("test-quality-check");

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Konsekvensanalyse af sagssystem",
                        "responsibleUser": { "uuid": "%s" },
                        "responsibleOu": { "uuid": "%s" },
                        "userUpdatedDate": "2026-09-01",
                        "comment": "En kommentar",
                        "conclusion": "Risikoen er acceptabel",
                        "qualityChecks": [ "%s" ],
                        "tags": [ { "id": %d } ],
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """.formatted(USER_UUID, OU_UUID, qualityCheck, tag.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Konsekvensanalyse af sagssystem"))
				.andExpect(jsonPath("$.fromExternalSource").value(false))
				.andExpect(jsonPath("$.responsibleUser.uuid").value(USER_UUID))
				.andExpect(jsonPath("$.responsibleOu.uuid").value(OU_UUID))
				.andExpect(jsonPath("$.userUpdatedDate").value("2026-09-01"))
				.andExpect(jsonPath("$.comment").value("En kommentar"))
				.andExpect(jsonPath("$.conclusion").value("Risikoen er acceptabel"))
				.andExpect(jsonPath("$.qualityChecks[0]").value(qualityCheck))
				.andExpect(jsonPath("$.screeningConclusion").value("GREY"))
				.andExpect(jsonPath("$.tags[0].value").value("GDPR"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void canCreateAnExternalDpia() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern analyse\", \"externalLink\": \"https://confluence/dpia\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.fromExternalSource").value(true))
				.andExpect(jsonPath("$.externalLink").value("https://confluence/dpia"));
	}

	@Test
	public void createRejectsUnknownReferences() throws Exception {
		assertCreateIsRejected("\"assets\": [ { \"id\": 999999999 } ]");
		assertCreateIsRejected("\"responsibleUser\": { \"uuid\": \"unknown\" }");
		assertCreateIsRejected("\"responsibleOu\": { \"uuid\": \"unknown\" }");
		assertCreateIsRejected("\"qualityChecks\": [ \"unknown\" ]");
		assertCreateIsRejected("\"checkedThreatAssessmentIds\": [ 999999999 ]");
		assertCreateIsRejected("\"tags\": [ { \"id\": 999999999 } ]");
	}

	@Test
	public void theReturnedVersionCanBeUsedToUpdateAndLeftOutFieldsAreCleared() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "Gammelt navn", "comment": "Kommentar", "responsibleUser": { "uuid": "%s" } }
                    """.formatted(USER_UUID)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Nyt navn\", \"conclusion\": \"Ny konklusion\" }".formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.conclusion").value("Ny konklusion"))
				.andExpect(jsonPath("$.comment").doesNotExist())
				.andExpect(jsonPath("$.responsibleUser").doesNotExist());
	}

	@Test
	public void updateRequiresAName() throws Exception {
		final int id = createDpia("Intern");
		flushAndClear();
		final String response = mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int version = JsonPath.read(response, "$.version");

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d }".formatted(version)))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \" \" }".formatted(version)))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void onlyExternalDpiasCanHaveALink() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Intern\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Intern\", \"externalLink\": \"https://confluence/dpia\" }".formatted(version)))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final int id = createDpia("Intern");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": 999, \"name\": \"Gammel\" }"))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void listContainsDpias() throws Exception {
		createDpia("Til listen");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Til listen')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesTheDpia() throws Exception {
		final int id = createDpia("Skal slettes");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownDpiaGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createDpia(final String name) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"" + name + "\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertCreateIsRejected(final String invalidField) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Konsekvensanalyse\", " + invalidField + " }"))
				.andExpect(status().isBadRequest());
	}

	// The choice list is seeded by the bootstrap, which does not run in tests
	private String createQualityCheck(final String identifier) {
		final ChoiceList list = choiceListDao.findByIdentifier(QUALITY_CHECK_LIST)
				.orElseGet(() -> choiceListDao.save(ChoiceList.builder().identifier(QUALITY_CHECK_LIST).name(QUALITY_CHECK_LIST).multiSelect(true).build()));
		final ChoiceValue value = choiceValueDao.save(ChoiceValue.builder().identifier(identifier).caption(identifier).build());
		list.getValues().add(value);
		return identifier;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
