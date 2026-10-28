package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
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

import static org.hamcrest.Matchers.startsWith;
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
 * Integration tests for {@link ChoiceListApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class ChoiceListApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/choice-lists";
	private static final String CUSTOM_LIST = "test-custom-list";
	private static final String FIXED_LIST = "test-fixed-list";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private ChoiceListDao choiceListDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private EntityManager entityManager;

	private ChoiceValue fixedValue;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		choiceListDao.save(ChoiceList.builder().identifier(CUSTOM_LIST).name("Tilpasselig testliste").multiSelect(false).customizable(true).build());
		final ChoiceList fixedList = choiceListDao.save(ChoiceList.builder().identifier(FIXED_LIST).name("Fast testliste").multiSelect(true).customizable(false).build());
		fixedValue = choiceValueDao.save(ChoiceValue.builder()
				.identifier("test-fixed-value").caption("Fast værdi").description("Kan ikke ændres").limitLower(1L).limitUpper(5L).build());
		fixedList.getValues().add(fixedValue);
		flushAndClear();
	}

	@Test
	public void listContainsTheChoiceListsWithoutValues() throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.identifier == '" + CUSTOM_LIST + "')].name").value("Tilpasselig testliste"))
				.andExpect(jsonPath("$.content[?(@.identifier == '" + CUSTOM_LIST + "')].customizable").value(true))
				.andExpect(jsonPath("$.content[?(@.identifier == '" + FIXED_LIST + "')].values").isEmpty());
	}

	@Test
	public void aSingleListShowsItsValues() throws Exception {
		mockMvc.perform(get(URL + "/{identifier}", FIXED_LIST).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.identifier").value(FIXED_LIST))
				.andExpect(jsonPath("$.multiSelect").value(true))
				.andExpect(jsonPath("$.customizable").value(false))
				.andExpect(jsonPath("$.values[0].identifier").value("test-fixed-value"))
				.andExpect(jsonPath("$.values[0].caption").value("Fast værdi"))
				.andExpect(jsonPath("$.values[0].editable").value(false))
				.andExpect(jsonPath("$.values[0].limitLower").value(1))
				.andExpect(jsonPath("$.values[0].limitUpper").value(5));

		mockMvc.perform(get(URL + "/{identifier}/values/{valueId}", FIXED_LIST, fixedValue.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.identifier").value("test-fixed-value"));
	}

	@Test
	public void canCreateValuesInACustomizableList() throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/values", CUSTOM_LIST)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"caption\": \"Uden identifier\", \"description\": \"Beskrivelse\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.identifier", startsWith(CUSTOM_LIST + "-")))
				.andExpect(jsonPath("$.caption").value("Uden identifier"))
				.andExpect(jsonPath("$.description").value("Beskrivelse"))
				.andExpect(jsonPath("$.editable").value(true));

		mockMvc.perform(post(URL + "/{identifier}/values", CUSTOM_LIST)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"test-own-identifier\", \"caption\": \"Med identifier\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").value("test-own-identifier"));
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", CUSTOM_LIST).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.values.length()").value(2));
	}

	@Test
	public void createRejectsInvalidValues() throws Exception {
		createValue(CUSTOM_LIST, "{ \"identifier\": \"test-dublet\", \"caption\": \"Første\" }");
		flushAndClear();

		assertCreateStatus(CUSTOM_LIST, "{ \"identifier\": \"test-dublet\", \"caption\": \"Anden\" }", 409);
		assertCreateStatus(CUSTOM_LIST, "{ \"description\": \"Uden titel\" }", 400);
		assertCreateStatus(CUSTOM_LIST, "{ \"caption\": \" \" }", 400);
		assertCreateStatus(CUSTOM_LIST, "{ \"identifier\": \"med mellemrum\", \"caption\": \"Ugyldig\" }", 400);
		assertCreateStatus(CUSTOM_LIST, "{ \"identifier\": \"med/skråstreg\", \"caption\": \"Ugyldig\" }", 400);
		assertCreateStatus(FIXED_LIST, "{ \"caption\": \"Liste der ikke kan tilpasses\" }", 400);
		assertCreateStatus("findes-ikke", "{ \"caption\": \"Ukendt liste\" }", 404);
	}

	@Test
	public void updateReplacesCaptionAndDescription() throws Exception {
		final int valueId = createValue(CUSTOM_LIST, "{ \"caption\": \"Gammel titel\", \"description\": \"Gammel beskrivelse\" }");
		flushAndClear();

		mockMvc.perform(put(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"caption\": \"Ny titel\", \"description\": \"Ny beskrivelse\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.caption").value("Ny titel"))
				.andExpect(jsonPath("$.description").value("Ny beskrivelse"));

		mockMvc.perform(put(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"caption\": \"Ny titel\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.description").doesNotExist());
	}

	@Test
	public void updateRejectsValuesThatCannotBeChanged() throws Exception {
		final int valueId = createValue(CUSTOM_LIST, "{ \"identifier\": \"test-value\", \"caption\": \"Værdi\" }");
		flushAndClear();

		assertUpdateStatus(CUSTOM_LIST, valueId, "{ \"identifier\": \"andet-id\", \"caption\": \"Nyt id\" }", 400);
		assertUpdateStatus(CUSTOM_LIST, valueId, "{ \"description\": \"Uden titel\" }", 400);
		assertUpdateStatus(FIXED_LIST, fixedValue.getId().intValue(), "{ \"caption\": \"Fast\" }", 400);
		assertUpdateStatus(CUSTOM_LIST, 999999999, "{ \"caption\": \"Ukendt\" }", 404);
		assertUpdateStatus("findes-ikke", valueId, "{ \"caption\": \"Ukendt liste\" }", 404);
		// A value is only found in the list it belongs to
		assertUpdateStatus(FIXED_LIST, valueId, "{ \"caption\": \"Forkert liste\" }", 400);
	}

	@Test
	public void deleteRemovesAnEditableValue() throws Exception {
		final int valueId = createValue(CUSTOM_LIST, "{ \"caption\": \"Skal slettes\" }");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, valueId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void deleteRejectsValuesThatCannotBeDeleted() throws Exception {
		mockMvc.perform(delete(URL + "/{identifier}/values/{valueId}", FIXED_LIST, fixedValue.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(delete(URL + "/{identifier}/values/{valueId}", CUSTOM_LIST, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{identifier}/values/{valueId}", "findes-ikke", 1L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownListGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{identifier}", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	// Keep this one last, a failed delete leaves the transaction of the test unusable
	@Test
	public void aValueInUseCannotBeDeleted() throws Exception {
		final ChoiceList statusList = choiceListDao.findByIdentifier("register-status").orElseThrow();
		statusList.setCustomizable(true);
		choiceListDao.save(statusList);
		flushAndClear();
		final String created = mockMvc.perform(post(URL + "/{identifier}/values", "register-status")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"test-status-i-brug\", \"caption\": \"I brug\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int valueId = JsonPath.read(created, "$.id");
		mockMvc.perform(post("/api/v1/registers")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"API-test: bruger status\", \"status\": { \"identifier\": \"test-status-i-brug\" } }"))
				.andExpect(status().isCreated());
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/values/{valueId}", "register-status", valueId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isConflict());
	}

	private int createValue(final String list, final String body) throws Exception {
		final String response = mockMvc.perform(post(URL + "/{identifier}/values", list)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertCreateStatus(final String list, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/values", list)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void assertUpdateStatus(final String list, final int valueId, final String body, final int expected) throws Exception {
		mockMvc.perform(put(URL + "/{identifier}/values/{valueId}", list, valueId)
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
