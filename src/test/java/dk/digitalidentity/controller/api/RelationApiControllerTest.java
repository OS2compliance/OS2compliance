package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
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

import static org.hamcrest.Matchers.greaterThan;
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
 * Integration tests for {@link RelationApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RelationApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/relations";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void twoResourcesCanBeRelatedAndTheRelationIsSeenFromBothSides() throws Exception {
		final int contact = createResource("/api/v1/contacts", "{ \"name\": \"En kontakt\" }");
		final int precaution = createResource("/api/v1/precautions", "{ \"name\": \"En foranstaltning\" }");
		flushAndClear();

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(contact, precaution)))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.relationId", greaterThan(0)))
				.andExpect(jsonPath("$.relatedId").value(precaution))
				.andExpect(jsonPath("$.relatedType").value("PRECAUTION"))
				.andExpect(jsonPath("$.relatedName").value("En foranstaltning"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int relationId = JsonPath.read(response, "$.relationId");
		flushAndClear();

		// Repeating it, also the other way around, changes nothing
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(precaution, contact)))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.relationId").value(relationId))
				.andExpect(jsonPath("$.relatedType").value("CONTACT"));

		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].relatedId").value(precaution))
				.andExpect(jsonPath("$[0].relatedType").value("PRECAUTION"));
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).param("type", "PRECAUTION").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).param("type", "DOCUMENT").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(precaution)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].relatedId").value(contact))
				.andExpect(jsonPath("$[0].relatedType").value("CONTACT"));
	}

	@Test
	public void thePropertiesOfARelationCanBeSetAndReplaced() throws Exception {
		final int contact = createResource("/api/v1/contacts", "{ \"name\": \"En kontakt\" }");
		final int precaution = createResource("/api/v1/precautions", "{ \"name\": \"En foranstaltning\" }");
		flushAndClear();

		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d, \"properties\": { \"reason\": \"Af hensyn til sikkerheden\" } }".formatted(contact, precaution)))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.properties.reason").value("Af hensyn til sikkerheden"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int relationId = JsonPath.read(response, "$.relationId");
		flushAndClear();

		mockMvc.perform(put(URL + "/{relationId}", relationId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"properties\": { \"other\": \"Ny\" } }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].properties.other").value("Ny"))
				.andExpect(jsonPath("$[0].properties.reason").doesNotExist());

		mockMvc.perform(put(URL + "/{relationId}", relationId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].properties").isEmpty());

		mockMvc.perform(put(URL + "/{relationId}", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void aRelationCanBeDeleted() throws Exception {
		final int contact = createResource("/api/v1/contacts", "{ \"name\": \"En kontakt\" }");
		final int precaution = createResource("/api/v1/precautions", "{ \"name\": \"En foranstaltning\" }");
		flushAndClear();
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(contact, precaution)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int relationId = JsonPath.read(response, "$.relationId");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{relationId}", relationId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		// Only the relation is gone, the resources are still there
		mockMvc.perform(get("/api/v1/contacts/{id}", contact).header("ApiKey", "dummy"))
				.andExpect(status().isOk());
		mockMvc.perform(delete(URL + "/{relationId}", relationId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void relationsToDeletedResourcesAreLeftOut() throws Exception {
		final int contact = createResource("/api/v1/contacts", "{ \"name\": \"En kontakt\" }");
		final int precaution = createResource("/api/v1/precautions", "{ \"name\": \"En foranstaltning\" }");
		flushAndClear();
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(contact, precaution)))
				.andExpect(status().isCreated());
		flushAndClear();
		mockMvc.perform(get("/api/v1/precautions/{id}", precaution).header("ApiKey", "dummy")).andExpect(status().isOk());

		// Deleting a precaution also removes its relations, so nothing is left to show
		mockMvc.perform(delete("/api/v1/precautions/{id}", precaution).header("ApiKey", "dummy"))
				.andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(contact, precaution)))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void invalidRelationsAreRejected() throws Exception {
		final int contact = createResource("/api/v1/contacts", "{ \"name\": \"En kontakt\" }");
		final int register = createResource("/api/v1/registers", "{ \"name\": \"En fortegnelse\" }");
		final int assessment = createResource("/api/v1/risk-assessments", "{ \"name\": \"Scenarie\", \"type\": \"SCENARIO\", \"registered\": true }");
		flushAndClear();

		assertCreateStatus("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(contact, contact), 400);
		assertCreateStatus("{ \"relatableId\": %d }".formatted(contact), 400);
		assertCreateStatus("{ \"relatedId\": %d }".formatted(contact), 400);
		assertCreateStatus("{ \"relatableId\": 999999999, \"relatedId\": %d }".formatted(contact), 404);
		assertCreateStatus("{ \"relatableId\": %d, \"relatedId\": 999999999 }".formatted(contact), 404);
		// What a risk assessment is about is changed through the risk assessment
		assertCreateStatus("{ \"relatableId\": %d, \"relatedId\": %d }".formatted(assessment, register), 400);
		mockMvc.perform(get(URL).param("relatableId", "999999999").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(get(URL).param("relatableId", String.valueOf(contact)).param("type", "FOO").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	private int createResource(final String url, final String body) throws Exception {
		final String response = mockMvc.perform(post(url)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertCreateStatus(final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL)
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
