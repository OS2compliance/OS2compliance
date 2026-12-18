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

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsInRelativeOrder;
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
 * Integration tests for {@link ThreatCatalogApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class ThreatCatalogApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/threat-catalogs";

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
	public void canCreateACatalogWithAndWithoutAnIdentifier() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"API-test: uden identifier\", \"hidden\": true }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").isNotEmpty())
				.andExpect(jsonPath("$.name").value("API-test: uden identifier"))
				.andExpect(jsonPath("$.hidden").value(true))
				.andExpect(jsonPath("$.inUse").value(false))
				.andExpect(jsonPath("$.threats").isEmpty());

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"test-catalog-own\", \"name\": \"API-test: med identifier\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").value("test-catalog-own"))
				.andExpect(jsonPath("$.hidden").value(false));
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.identifier == 'test-catalog-own')].name").value(hasItem("API-test: med identifier")));
	}

	@Test
	public void createRejectsInvalidCatalogs() throws Exception {
		createCatalog("test-dublet");
		flushAndClear();

		assertCreateStatus("{ \"identifier\": \"test-dublet\", \"name\": \"Dublet\" }", 409);
		assertCreateStatus("{ \"hidden\": true }", 400);
		assertCreateStatus("{ \"name\": \" \" }", 400);
		assertCreateStatus("{ \"identifier\": \"med mellemrum\", \"name\": \"Ugyldig\" }", 400);
	}

	@Test
	public void updateReplacesNameAndHidden() throws Exception {
		createCatalog("test-update");
		flushAndClear();

		mockMvc.perform(put(URL + "/{identifier}", "test-update")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Nyt navn\", \"hidden\": true }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-update").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.hidden").value(true));

		mockMvc.perform(put(URL + "/{identifier}", "test-update")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Nyt navn\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-update").header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.hidden").value(false));

		mockMvc.perform(put(URL + "/{identifier}", "test-update")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"andet\", \"name\": \"Nyt id\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/{identifier}", "findes-ikke")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void threatsArePlacedLastInTheirTypeAndListedByTypeAndOrder() throws Exception {
		createCatalog("test-threats");
		createThreat("test-threats", "t1", "Teknisk", "Første tekniske");
		createThreat("test-threats", "t2", "Teknisk", "Anden tekniske");
		createThreat("test-threats", "o1", "Organisatorisk", "Første organisatoriske");
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-threats").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[*].identifier", containsInRelativeOrder("o1", "t1", "t2")))
				.andExpect(jsonPath("$.threats[?(@.identifier == 't1')].sortKey").value(hasItem(1)))
				.andExpect(jsonPath("$.threats[?(@.identifier == 't2')].sortKey").value(hasItem(2)))
				.andExpect(jsonPath("$.threats[?(@.identifier == 'o1')].sortKey").value(hasItem(1)))
				.andExpect(jsonPath("$.threats[?(@.identifier == 't1')].inUse").value(hasItem(false)));
		mockMvc.perform(get(URL + "/{identifier}/threats/{threatIdentifier}", "test-threats", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.description").value("Første tekniske"));
	}

	@Test
	public void createThreatRejectsInvalidThreats() throws Exception {
		createCatalog("test-invalid");
		createThreat("test-invalid", "dublet", "Teknisk", "Trussel");
		flushAndClear();

		assertThreatCreateStatus("test-invalid", "{ \"identifier\": \"dublet\", \"threatType\": \"Teknisk\", \"description\": \"Dublet\" }", 409);
		assertThreatCreateStatus("test-invalid", "{ \"description\": \"Uden type\" }", 400);
		assertThreatCreateStatus("test-invalid", "{ \"threatType\": \"Teknisk\" }", 400);
		assertThreatCreateStatus("test-invalid", "{ \"identifier\": \"med/skråstreg\", \"threatType\": \"Teknisk\", \"description\": \"Ugyldig\" }", 400);
		assertThreatCreateStatus("findes-ikke", "{ \"threatType\": \"Teknisk\", \"description\": \"Ukendt katalog\" }", 404);
	}

	@Test
	public void changingTheTypeOfAThreatPlacesItLastInTheNewType() throws Exception {
		createCatalog("test-type");
		createThreat("test-type", "t1", "Teknisk", "Teknisk");
		createThreat("test-type", "o1", "Organisatorisk", "Organisatorisk 1");
		createThreat("test-type", "o2", "Organisatorisk", "Organisatorisk 2");
		flushAndClear();

		mockMvc.perform(put(URL + "/{identifier}/threats/{threatIdentifier}", "test-type", "t1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threatType\": \"organisatorisk\", \"description\": \"Nu organisatorisk\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/threats/{threatIdentifier}", "test-type", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threatType").value("organisatorisk"))
				.andExpect(jsonPath("$.description").value("Nu organisatorisk"))
				.andExpect(jsonPath("$.sortKey").value(3));

		mockMvc.perform(put(URL + "/{identifier}/threats/{threatIdentifier}", "test-type", "o1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"andet\", \"threatType\": \"Organisatorisk\", \"description\": \"Nyt id\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/{identifier}/threats/{threatIdentifier}", "test-type", "findes-ikke")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threatType\": \"Teknisk\", \"description\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void threatsCanBeMovedWithinTheirType() throws Exception {
		createCatalog("test-move");
		createThreat("test-move", "a", "Teknisk", "A");
		createThreat("test-move", "b", "Teknisk", "B");
		createThreat("test-move", "c", "Teknisk", "C");
		createThreat("test-move", "x", "Organisatorisk", "X");
		flushAndClear();

		move("test-move", "c", "move-up");
		assertOrder("test-move", "x", "a", "c", "b");
		move("test-move", "a", "move-down");
		assertOrder("test-move", "x", "c", "a", "b");
		// The first cannot move up, the last cannot move down, and the threat of the other type is not moved
		move("test-move", "c", "move-up");
		move("test-move", "b", "move-down");
		move("test-move", "x", "move-up");
		assertOrder("test-move", "x", "c", "a", "b");
		mockMvc.perform(post(URL + "/{identifier}/threats/{threatIdentifier}/move-up", "test-move", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void deleteRemovesAThreatAndACatalog() throws Exception {
		createCatalog("test-delete");
		createThreat("test-delete", "t1", "Teknisk", "Skal slettes");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/threats/{threatIdentifier}", "test-delete", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}/threats/{threatIdentifier}", "test-delete", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());

		mockMvc.perform(delete(URL + "/{identifier}", "test-delete").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-delete").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void aCatalogAndAThreatInUseCannotBeDeleted() throws Exception {
		createCatalog("test-in-use");
		createThreat("test-in-use", "t1", "Teknisk", "Besvaret");
		createThreat("test-in-use", "t2", "Teknisk", "Ikke besvaret");
		flushAndClear();
		final String response = mockMvc.perform(post("/api/v1/risk-assessments")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"API-test: bruger kataloget\", \"type\": \"SCENARIO\", \"registered\": true, \"threatCatalogs\": [ { \"identifier\": \"test-in-use\" } ] }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int assessmentId = JsonPath.read(response, "$.id");
		mockMvc.perform(put("/api/v1/risk-assessments/{id}/threats", assessmentId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threats\": [ { \"catalogThreatIdentifier\": \"t1\", \"probability\": 2 } ] }"))
				.andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-in-use").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.inUse").value(true))
				.andExpect(jsonPath("$.threats[?(@.identifier == 't1')].inUse").value(hasItem(true)))
				.andExpect(jsonPath("$.threats[?(@.identifier == 't2')].inUse").value(hasItem(false)));

		mockMvc.perform(delete(URL + "/{identifier}/threats/{threatIdentifier}", "test-in-use", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isConflict());
		mockMvc.perform(delete(URL + "/{identifier}", "test-in-use").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isConflict());
		// A threat that has not been answered can still be deleted
		mockMvc.perform(delete(URL + "/{identifier}/threats/{threatIdentifier}", "test-in-use", "t2").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
	}

	@Test
	public void unknownCatalogGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{identifier}", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{identifier}", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(get(URL + "/{identifier}/threats/{threatIdentifier}", "findes-ikke", "t1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private void createCatalog(final String identifier) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"" + identifier + "\", \"name\": \"Katalog " + identifier + "\" }"))
				.andExpect(status().isCreated());
	}

	private void createThreat(final String catalog, final String identifier, final String type, final String description) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/threats", catalog)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"%s\", \"threatType\": \"%s\", \"description\": \"%s\" }".formatted(identifier, type, description)))
				.andExpect(status().isCreated());
	}

	private void move(final String catalog, final String threat, final String direction) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/threats/{threatIdentifier}/" + direction, catalog, threat).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void assertOrder(final String catalog, final String first, final String second, final String third, final String fourth) throws Exception {
		mockMvc.perform(get(URL + "/{identifier}", catalog).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[*].identifier", containsInRelativeOrder(first, second, third, fourth)));
	}

	private void assertCreateStatus(final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void assertThreatCreateStatus(final String catalog, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/threats", catalog)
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
