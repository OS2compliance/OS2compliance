package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.TaskService;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static dk.digitalidentity.Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID;

/**
 * Integration tests for {@link RegisterApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RegisterApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/registers";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private TagDao tagDao;
	@Autowired
	private RegisterService registerService;
	@Autowired
	private TaskService taskService;
	@Autowired
	private RelationService relationService;
	@Autowired
	private EntityManager entityManager;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private ChoiceListDao choiceListDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;

	private User user;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		user = userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
	}

	@Test
	public void canCreateRegisterWithAllFields() throws Exception {
		final Tag tag = tagDao.save(Tag.builder().value("GDPR").build());

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Sagsbehandling",
                        "description": "Beskrivelse",
                        "criticality": "CRITICAL",
                        "responsibleUsers": [ { "uuid": "%s" } ],
                        "customResponsibleUsers": [ { "uuid": "%s" } ],
                        "informationResponsible": "Dataansvarlig",
                        "emergencyPlanLink": "https://confluence/emergency",
                        "securityPrecautions": "Adgangsstyring",
                        "purpose": "Formål",
                        "purposeNotes": "Noter",
                        "consent": "Samtykke",
                        "informationObligation": "YES",
                        "informationObligationDesc": "Beskrivelse af oplysningspligt",
                        "supplementalLegalBasis": "Supplerende",
                        "otherLegalReferences": "Andre",
                        "tags": [ { "id": %d } ],
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """.formatted(USER_UUID, USER_UUID, tag.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Sagsbehandling"))
				.andExpect(jsonPath("$.criticality").value("CRITICAL"))
				.andExpect(jsonPath("$.responsibleUsers[0].uuid").value(USER_UUID))
				.andExpect(jsonPath("$.customResponsibleUsers[0].uuid").value(USER_UUID))
				.andExpect(jsonPath("$.emergencyPlanLink").value("https://confluence/emergency"))
				.andExpect(jsonPath("$.purpose").value("Formål"))
				.andExpect(jsonPath("$.informationObligation").value("YES"))
				.andExpect(jsonPath("$.tags[0].value").value("GDPR"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void createRequiresName() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Uden navn\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void createRejectsUnknownReferences() throws Exception {
		assertCreateIsRejected("\"responsibleUsers\": [ { \"uuid\": \"unknown\" } ]");
		assertCreateIsRejected("\"responsibleOus\": [ { \"uuid\": \"unknown\" } ]");
		assertCreateIsRejected("\"status\": { \"identifier\": \"unknown\" }");
		assertCreateIsRejected("\"registerRegarding\": [ { \"identifier\": \"unknown\" } ]");
		assertCreateIsRejected("\"gdprChoices\": [ \"unknown\" ]");
		assertCreateIsRejected("\"kleMainGroups\": [ \"unknown\" ]");
		assertCreateIsRejected("\"kleGroups\": [ \"unknown\" ]");
		assertCreateIsRejected("\"kleSubjects\": [ \"unknown\" ]");
		assertCreateIsRejected("\"relevantLegalReferences\": [ \"unknown\" ]");
		assertCreateIsRejected("\"tags\": [ { \"id\": 999999999 } ]");
	}

	@Test
	public void listContainsRegisters() throws Exception {
		createRegister("Register til liste");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Register til liste')]").isNotEmpty());
	}

	@Test
	public void readUnknownRegisterGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void updateReplacesFieldsAndClearsLeftOutOnes() throws Exception {
		final Register register = createRegister("Gammelt navn");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "version": %d, "name": "Nyt navn", "purpose": "Nyt formål" }
                    """.formatted(register.getVersion())))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.purpose").value("Nyt formål"))
				.andExpect(jsonPath("$.responsibleUsers").isEmpty());
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final Register register = createRegister("Register");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "version": %d, "name": "Register" }
                    """.formatted(register.getVersion() + 1)))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void updateKeepsPropertyManagedByOs2compliance() throws Exception {
		final Register register = newRegister("Register");
		register.getProperties().add(Property.builder().key("asset_assessment").value("RED").entity(register).build());
		final Register saved = registerService.save(register);
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", saved.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "version": %d,
                        "name": "Register",
                        "properties": [
                            { "key": "mysystem_id", "value": "1234ABC" },
                            { "key": "asset_assessment", "value": "GREEN" }
                        ]
                    }
                    """.formatted(saved.getVersion())))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", saved.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.properties[?(@.key == 'asset_assessment')].value").value(hasItem("RED")))
				.andExpect(jsonPath("$.properties[?(@.key == 'mysystem_id')].value").value(hasItem("1234ABC")));
	}

	@Test
	public void deleteRemovesRegisterAndItsControls() throws Exception {
		final Register register = createRegister("Register der slettes");
		final Task control = new Task();
		control.setName("Kontrol");
		control.setTaskType(TaskType.CHECK);
		control.setNextDeadline(LocalDate.now().plusDays(30));
		control.setResponsibleUsers(new HashSet<>(Set.of(user)));
		final Task savedControl = taskService.saveTask(control);
		relationService.addRelation(register, savedControl);
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		assertTrue(taskService.findById(savedControl.getId()).isEmpty());
	}

	@Test
	public void canSetStatusRegardingAndGdprChoicesAndStatusIsKeptOnUpdate() throws Exception {
		final String statusIdentifier = choiceService.findChoiceValuesForListIdentifier("register-status").stream()
				.map(ChoiceValue::getIdentifier)
				.filter(identifier -> !CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID.equals(identifier))
				.findFirst()
				.orElse(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID);
		final String regarding = createChoiceValue("record-of-processing-activity-regarding", "test-regarding");
		final String gdprArticle = createChoiceValue("register-gdpr", "test-gdpr");
		final String gdprParagraph6 = createChoiceValue("register-gdpr-p6", "test-gdpr-p6");

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Register",
                        "status": { "identifier": "%s" },
                        "registerRegarding": [ { "identifier": "%s" } ],
                        "gdprChoices": [ "%s", "%s" ]
                    }
                    """.formatted(statusIdentifier, regarding, gdprArticle, gdprParagraph6)))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.status.identifier").value(statusIdentifier))
				.andExpect(jsonPath("$.registerRegarding[0].identifier").value(regarding))
				.andExpect(jsonPath("$.gdprChoices", containsInAnyOrder(gdprArticle, gdprParagraph6)))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		// The status is kept when left out, the lists are cleared
		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "version": %d, "name": "Register" }
                    """.formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.status.identifier").value(statusIdentifier))
				.andExpect(jsonPath("$.registerRegarding").isEmpty())
				.andExpect(jsonPath("$.gdprChoices").isEmpty());
	}

	// The choice lists are seeded by the bootstrap, which does not run in tests
	private String createChoiceValue(final String listIdentifier, final String identifier) {
		final ChoiceList list = choiceListDao.findByIdentifier(listIdentifier)
				.orElseGet(() -> choiceListDao.save(ChoiceList.builder().identifier(listIdentifier).name(listIdentifier).multiSelect(true).build()));
		final ChoiceValue value = choiceValueDao.save(ChoiceValue.builder().identifier(identifier).caption(identifier).build());
		list.getValues().add(value);
		return identifier;
	}

	private void assertCreateIsRejected(final String invalidField) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Register\", " + invalidField + " }"))
				.andExpect(status().isBadRequest());
	}

	private Register createRegister(final String name) {
		final Register register = newRegister(name);
		register.setResponsibleUsers(new ArrayList<>(List.of(user)));
		return registerService.save(register);
	}

	// The status column is not nullable, so a register always needs one
	private Register newRegister(final String name) {
		final Register register = new Register();
		register.setName(name);
		register.setStatus(choiceService.getValue(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		return register;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
