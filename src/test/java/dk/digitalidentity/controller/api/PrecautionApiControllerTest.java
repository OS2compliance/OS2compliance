package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ContactDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Contact;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.PrecautionService;
import dk.digitalidentity.service.RelationService;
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

/**
 * Integration tests for {@link PrecautionApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class PrecautionApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/precautions";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private PrecautionService precautionService;
	@Autowired
	private ContactDao contactDao;
	@Autowired
	private RelationService relationService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void canCreateAPrecaution() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Totrinsgodkendelse",
                        "description": "Alle ændringer godkendes af en anden",
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Totrinsgodkendelse"))
				.andExpect(jsonPath("$.description").value("Alle ændringer godkendes af en anden"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void createRequiresAName() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Uden navn\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void theReturnedVersionCanBeUsedToUpdateAndLeftOutFieldsAreCleared() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Gammelt navn\", \"description\": \"Gammel beskrivelse\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Nyt navn\" }".formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.description").doesNotExist());
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final int id = createPrecaution("Foranstaltning");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": 999, \"name\": \"Gammel\" }"))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void listContainsPrecautions() throws Exception {
		createPrecaution("Til listen");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Til listen')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesThePrecautionAndItsRelations() throws Exception {
		final int id = createPrecaution("Skal slettes");
		final Contact contact = new Contact();
		contact.setName("En kontakt");
		contactDao.save(contact);
		flushAndClear();
		final var precaution = precautionService.get((long) id).orElseThrow();
		relationService.addRelation(precaution, entityManager.find(Contact.class, contact.getId()));
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		final var reloadedContact = entityManager.find(Contact.class, contact.getId());
		assertTrue(relationService.findRelatedToWithType(reloadedContact, RelationType.PRECAUTION).isEmpty());
	}

	@Test
	public void unknownPrecautionGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createPrecaution(final String name) throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"" + name + "\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
