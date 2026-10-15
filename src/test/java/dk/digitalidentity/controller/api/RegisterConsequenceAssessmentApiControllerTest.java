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
 * Integration tests for {@link RegisterConsequenceAssessmentApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RegisterConsequenceAssessmentApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/registers/{id}/consequence-assessment";
	private static final String COLUMN_LIST = "organisation-assessment-columns";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private RegisterService registerService;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private ChoiceListDao choiceListDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void newRegisterHasEmptyConsequenceAssessment() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment").doesNotExist())
				.andExpect(jsonPath("$.confidentialityRegistered").doesNotExist())
				.andExpect(jsonPath("$.organisationColumns").isEmpty());
	}

	@Test
	public void overallAssessmentIsCalculatedFromTheHighestValue() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "assessment": "RED",
                        "confidentialityRegistered": 2,
                        "registeredReason": "Begrundelse",
                        "integrityOrganisation": 3,
                        "organisationReason": "Organisation",
                        "availabilitySociety": 1,
                        "authenticitySociety": 1,
                        "societyReason": "Samfund"
                    }
                    """))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment").value("ORANGE"))
				.andExpect(jsonPath("$.confidentialityRegistered").value(2))
				.andExpect(jsonPath("$.registeredReason").value("Begrundelse"))
				.andExpect(jsonPath("$.integrityOrganisation").value(3))
				.andExpect(jsonPath("$.organisationReason").value("Organisation"))
				.andExpect(jsonPath("$.availabilitySociety").value(1))
				.andExpect(jsonPath("$.authenticitySociety").value(1))
				.andExpect(jsonPath("$.societyReason").value("Samfund"));
	}

	@Test
	public void leftOutValuesAreCleared() throws Exception {
		final Register register = createRegister();
		flushAndClear();
		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"confidentialityRegistered\": 4 }"))
				.andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.confidentialityRegistered").doesNotExist())
				.andExpect(jsonPath("$.assessment").doesNotExist());
	}

	@Test
	public void valuesMustBeOnTheScale() throws Exception {
		final Register register = createRegister();
		flushAndClear();

		assertUpdateIsRejected(register, "{ \"confidentialityRegistered\": 0 }");
		assertUpdateIsRejected(register, "{ \"integritySociety\": 5 }");
		assertUpdateIsRejected(register, "{ \"organisationColumns\": [ { \"identifier\": \"%s\", \"integrity\": 9 } ] }".formatted(createColumn("test-column-a")));
	}

	@Test
	public void organisationValuesAreCalculatedFromTheColumns() throws Exception {
		final String columnA = createColumn("test-column-a");
		final String columnB = createColumn("test-column-b");
		final Register register = createRegister();
		flushAndClear();

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "confidentialityOrganisation": 1,
                        "organisationColumns": [
                            { "identifier": "%s", "confidentiality": 3, "integrity": 1 },
                            { "identifier": "%s", "confidentiality": 2, "availability": 4 }
                        ]
                    }
                    """.formatted(columnA, columnB)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.organisationColumns.length()").value(2))
				.andExpect(jsonPath("$.confidentialityOrganisation").value(3))
				.andExpect(jsonPath("$.integrityOrganisation").value(1))
				.andExpect(jsonPath("$.availabilityOrganisation").value(4))
				.andExpect(jsonPath("$.assessment").value("RED"));

		mockMvc.perform(put(URL, register.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "organisationColumns": [ { "identifier": "%s", "confidentiality": 2 } ] }
                    """.formatted(columnB)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL, register.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.organisationColumns.length()").value(1))
				.andExpect(jsonPath("$.organisationColumns[0].identifier").value(columnB))
				.andExpect(jsonPath("$.confidentialityOrganisation").value(2))
				.andExpect(jsonPath("$.integrityOrganisation").doesNotExist())
				.andExpect(jsonPath("$.assessment").value("YELLOW"));
	}

	@Test
	public void updateRejectsUnknownAndDuplicateColumns() throws Exception {
		final String column = createColumn("test-column-a");
		final Register register = createRegister();
		flushAndClear();

		assertUpdateIsRejected(register, "{ \"organisationColumns\": [ { \"identifier\": \"unknown\" } ] }");
		assertUpdateIsRejected(register, "{ \"organisationColumns\": [ { \"identifier\": \" \" } ] }");
		assertUpdateIsRejected(register, """
            { "organisationColumns": [ { "identifier": "%s" }, { "identifier": "%s" } ] }
            """.formatted(column, column));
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

	// The choice list is seeded by the bootstrap, which does not run in tests
	private String createColumn(final String identifier) {
		final ChoiceList list = choiceListDao.findByIdentifier(COLUMN_LIST)
				.orElseGet(() -> choiceListDao.save(ChoiceList.builder().identifier(COLUMN_LIST).name(COLUMN_LIST).multiSelect(true).build()));
		final ChoiceValue value = choiceValueDao.save(ChoiceValue.builder().identifier(identifier).caption(identifier).build());
		list.getValues().add(value);
		return identifier;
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
