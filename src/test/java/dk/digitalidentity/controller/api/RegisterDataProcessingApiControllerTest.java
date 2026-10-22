package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Register;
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

import java.util.Optional;

import static dk.digitalidentity.Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link RegisterDataProcessingApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RegisterDataProcessingApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/registers/{id}/data-processing";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private RegisterService registerService;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private EntityManager entityManager;
	@Autowired
	private ChoiceListDao choiceListDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void newRegisterHasEmptyDataProcessing() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.deletionAppliesToAll").value(false))
				.andExpect(jsonPath("$.personCategories").isEmpty());
	}

	@Test
	public void canUpdateScalarFieldsAndAnswers() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "typesOfPersonalInformationFreetext": "Fritekst",
                        "deletionProcedure": "YES",
                        "deletionProcedureLink": "https://confluence/sletning",
                        "elaboration": "Uddybning",
                        "deletionAppliesToAll": true,
                        "userManagementProcedure": "NO",
                        "userManagementProcedureLink": "https://confluence/brugere",
                        "loggingProcedure": "UNKNOWN",
                        "loggingProcedureLink": "https://confluence/log",
                        "remarks": "Bemærkninger"
                    }
                    """))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.typesOfPersonalInformationFreetext").value("Fritekst"))
				.andExpect(jsonPath("$.deletionProcedure").value("YES"))
				.andExpect(jsonPath("$.deletionProcedureLink").value("https://confluence/sletning"))
				.andExpect(jsonPath("$.elaboration").value("Uddybning"))
				.andExpect(jsonPath("$.deletionAppliesToAll").value(true))
				.andExpect(jsonPath("$.userManagementProcedure").value("NO"))
				.andExpect(jsonPath("$.userManagementProcedureLink").value("https://confluence/brugere"))
				.andExpect(jsonPath("$.loggingProcedure").value("UNKNOWN"))
				.andExpect(jsonPath("$.loggingProcedureLink").value("https://confluence/log"))
				.andExpect(jsonPath("$.remarks").value("Bemærkninger"));
	}

	@Test
	public void canUpdateAndClearCategoriesWithReceivers() throws Exception {
		final String accessWho = anyIdentifier("dp-access-who-list");
		final String accessCount = anyIdentifier("dp-access-count-list");
		final String personCount = anyIdentifier("dp-count-processing-list");
		final String storageTime = anyIdentifier("dp-person-storage-duration-list");
		final String category = anyIdentifier("dp-categories-list");
		final String information = anyIdentifier("dp-person-categories-list");
		final String receiver = anyIdentifier("dp-receiver-list");
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "accessWhoIdentifiers": [ "%s" ],
                        "accessCountIdentifier": "%s",
                        "personCountIdentifier": "%s",
                        "storageTimeIdentifiers": [ "%s" ],
                        "personCategories": [
                            {
                                "categoryIdentifier": "%s",
                                "informationIdentifiers": [ "%s" ],
                                "informationPassedOn": "YES",
                                "receivers": [ { "identifier": "%s", "location": "OUTSIDE_EU" } ],
                                "receiverComment": "Kommentar",
                                "note": "Note"
                            }
                        ]
                    }
                    """.formatted(accessWho, accessCount, personCount, storageTime, category, information, receiver)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.accessWhoIdentifiers[0]").value(accessWho))
				.andExpect(jsonPath("$.accessCountIdentifier").value(accessCount))
				.andExpect(jsonPath("$.personCountIdentifier").value(personCount))
				.andExpect(jsonPath("$.storageTimeIdentifiers[0]").value(storageTime))
				.andExpect(jsonPath("$.personCategories[0].categoryIdentifier").value(category))
				.andExpect(jsonPath("$.personCategories[0].informationIdentifiers[0]").value(information))
				.andExpect(jsonPath("$.personCategories[0].informationPassedOn").value("YES"))
				.andExpect(jsonPath("$.personCategories[0].receivers[0].identifier").value(receiver))
				.andExpect(jsonPath("$.personCategories[0].receivers[0].location").value("OUTSIDE_EU"))
				.andExpect(jsonPath("$.personCategories[0].receiverComment").value("Kommentar"))
				.andExpect(jsonPath("$.personCategories[0].note").value("Note"));

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.personCategories").isEmpty())
				.andExpect(jsonPath("$.accessWhoIdentifiers").isEmpty());
	}

	@Test
	public void updateRejectsUnknownIdentifiers() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		assertUpdateIsRejected(register, "{ \"accessWhoIdentifiers\": [ \"unknown\" ] }");
		assertUpdateIsRejected(register, "{ \"accessCountIdentifier\": \"unknown\" }");
		assertUpdateIsRejected(register, "{ \"personCountIdentifier\": \"unknown\" }");
		assertUpdateIsRejected(register, "{ \"storageTimeIdentifiers\": [ \"unknown\" ] }");
		assertUpdateIsRejected(register, "{ \"personCategories\": [ { \"categoryIdentifier\": \"unknown\" } ] }");
		assertUpdateIsRejected(register, "{ \"personCategories\": [ { \"categoryIdentifier\": \" \" } ] }");
	}

	@Test
	public void updateRejectsUnknownDetailsOfAValidCategory() throws Exception {
		final String category = anyIdentifier("dp-categories-list");
		final Register register = createRegister();
		flushAndClear();

		assertUpdateIsRejected(register, """
            { "personCategories": [ { "categoryIdentifier": "%s", "informationIdentifiers": [ "unknown" ] } ] }
            """.formatted(category));
		assertUpdateIsRejected(register, """
            { "personCategories": [ { "categoryIdentifier": "%s", "receivers": [ { "identifier": "unknown" } ] } ] }
            """.formatted(category));
	}

	@Test
	public void unknownRegisterGivesNotFound() throws Exception {
		mockMvc.perform(get(URL, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(put(URL, 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private void assertUpdateIsRejected(final Register register, final String body) throws Exception {
		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	// The data processing choice lists are seeded by the bootstrap, which does not run in tests
	private String anyIdentifier(final String listIdentifier) {
		final Optional<String> existing = choiceService.findChoiceValuesForListIdentifier(listIdentifier).stream()
				.map(ChoiceValue::getIdentifier)
				.findFirst();
		if (existing.isPresent()) {
			return existing.get();
		}
		final ChoiceList list = choiceListDao.findByIdentifier(listIdentifier)
				.orElseGet(() -> choiceListDao.save(ChoiceList.builder().identifier(listIdentifier).name(listIdentifier).multiSelect(true).build()));
		final ChoiceValue value = choiceValueDao.save(ChoiceValue.builder().identifier("test-" + listIdentifier).caption("Test").build());
		list.getValues().add(value);
		return value.getIdentifier();
	}

	private Register createRegister() {
		final Register register = new Register();
		register.setName("Register");
		// The status column is not nullable, so a register always needs one
		register.setStatus(choiceService.getValue(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		return registerService.save(register);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
