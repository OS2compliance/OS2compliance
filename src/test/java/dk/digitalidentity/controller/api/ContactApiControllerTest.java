package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Precaution;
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
 * Integration tests for {@link ContactApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class ContactApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/contacts";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private PrecautionService precautionService;
	@Autowired
	private RelationService relationService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void canCreateAContactPerson() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Anders Bording Carlsen",
                        "role": "Systemejer",
                        "phone": "12345678",
                        "mail": "abc@example.dk",
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Anders Bording Carlsen"))
				.andExpect(jsonPath("$.role").value("Systemejer"))
				.andExpect(jsonPath("$.phone").value("12345678"))
				.andExpect(jsonPath("$.mail").value("abc@example.dk"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void createRequiresAName() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"role\": \"Systemejer\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void theReturnedVersionCanBeUsedToUpdateAndLeftOutFieldsAreCleared() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Gammelt navn\", \"role\": \"Systemejer\", \"phone\": \"12345678\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		final int version = JsonPath.read(response, "$.version");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Nyt navn\", \"mail\": \"ny@example.dk\" }".formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.mail").value("ny@example.dk"))
				.andExpect(jsonPath("$.role").doesNotExist())
				.andExpect(jsonPath("$.phone").doesNotExist());
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final int id = createContact("Kontakt");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": 999, \"name\": \"Gammel\" }"))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void listContainsContacts() throws Exception {
		createContact("Til listen");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Til listen')]").isNotEmpty());
	}

	@Test
	public void deleteRemovesTheContactAndItsRelations() throws Exception {
		final int id = createContact("Skal slettes");
		final Precaution precaution = new Precaution();
		precaution.setName("En foranstaltning");
		precautionService.save(precaution);
		flushAndClear();
		final var contact = entityManager.find(dk.digitalidentity.model.entity.Contact.class, (long) id);
		relationService.addRelation(precaution, contact);
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		final var reloaded = entityManager.find(Precaution.class, precaution.getId());
		assertTrue(relationService.findRelatedToWithType(reloaded, RelationType.CONTACT).isEmpty());
	}

	@Test
	public void unknownContactGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createContact(final String name) throws Exception {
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
