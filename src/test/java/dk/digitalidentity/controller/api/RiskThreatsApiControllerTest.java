package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ThreatCatalogDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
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
import java.util.ArrayList;
import java.util.Optional;

import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;

/**
 * Integration tests for {@link RiskThreatsApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RiskThreatsApiControllerTest extends BaseIntegrationTest {
	private static final String ASSESSMENTS_URL = "/api/v1/risk-assessments";
	private static final String URL = "/api/v1/risk-assessments/{id}/threats";
	private static final String CATALOG = "test-catalog";
	private static final String OTHER_CATALOG = "other-test-catalog";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private ThreatCatalogDao threatCatalogDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		createCatalog(CATALOG, "test-threat-1", "test-threat-2");
		createCatalog(OTHER_CATALOG, "other-threat-1");
	}

	@Test
	public void listsTheThreatsOfTheSelectedCatalogsWithoutAnswers() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats.length()").value(2))
				.andExpect(jsonPath("$.threats[*].catalogThreatIdentifier", containsInRelativeOrder("test-threat-1", "test-threat-2")))
				.andExpect(jsonPath("$.threats[0].catalogIdentifier").value(CATALOG))
				.andExpect(jsonPath("$.threats[0].description").value("Beskrivelse af test-threat-1"))
				.andExpect(jsonPath("$.threats[0].notRelevant").value(false))
				.andExpect(jsonPath("$.threats[0].probability").doesNotExist());
	}

	@Test
	public void answersGiveTheOverallAssessmentItsColour() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "probability": 3, "confidentialityRegistered": 4,
                             "problem": "Et problem", "additionalMeasures": "Flere tiltag", "method": "MITIGER", "elaboration": "Uddybning" } ] }
            """);
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].probability").value(3))
				.andExpect(jsonPath("$.threats[0].confidentialityRegistered").value(4))
				.andExpect(jsonPath("$.threats[0].problem").value("Et problem"))
				.andExpect(jsonPath("$.threats[0].additionalMeasures").value("Flere tiltag"))
				.andExpect(jsonPath("$.threats[0].method").value("MITIGER"))
				.andExpect(jsonPath("$.threats[0].elaboration").value("Uddybning"));
		assertAssessmentColour(id, "RED");

		// The residual risk counts when the threat is handled
		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "probability": 3, "confidentialityRegistered": 4,
                             "method": "MITIGER", "residualRiskProbability": 1, "residualRiskConsequence": 1 } ] }
            """);
		flushAndClear();
		assertAssessmentColour(id, "GREEN");
	}

	@Test
	public void theMethodAndNotRelevantClearValuesLikeInTheUserInterface() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "probability": 2, "confidentialityRegistered": 2,
                             "method": "ACCEPT", "residualRiskProbability": 1, "residualRiskConsequence": 1 },
                           { "catalogThreatIdentifier": "test-threat-2", "notRelevant": true, "probability": 4, "confidentialityRegistered": 4 } ] }
            """);
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].method").value("ACCEPT"))
				.andExpect(jsonPath("$.threats[0].residualRiskProbability").doesNotExist())
				.andExpect(jsonPath("$.threats[0].residualRiskConsequence").doesNotExist())
				.andExpect(jsonPath("$.threats[1].notRelevant").value(true))
				.andExpect(jsonPath("$.threats[1].probability").doesNotExist())
				.andExpect(jsonPath("$.threats[1].confidentialityRegistered").doesNotExist());
	}

	@Test
	public void threatsThatAreLeftOutAreResetToUnanswered() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "probability": 2, "problem": "Første" },
                           { "catalogThreatIdentifier": "test-threat-2", "probability": 3, "problem": "Anden" } ] }
            """);
		flushAndClear();
		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "problem": "Rettet" } ] }
            """);
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].problem").value("Rettet"))
				.andExpect(jsonPath("$.threats[0].probability").doesNotExist())
				.andExpect(jsonPath("$.threats[1].problem").doesNotExist())
				.andExpect(jsonPath("$.threats[1].probability").doesNotExist());
	}

	@Test
	public void aSingleThreatCanBeReplacedWithoutTouchingTheOthers() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();
		putThreats(id, """
            { "threats": [ { "catalogThreatIdentifier": "test-threat-1", "probability": 2, "problem": "Første" },
                           { "catalogThreatIdentifier": "test-threat-2", "probability": 3, "problem": "Anden" } ] }
            """);
		flushAndClear();

		putThreat(id, "catalog/test-threat-1", "{ \"problem\": \"Rettet\" }", 204);
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].problem").value("Rettet"))
				.andExpect(jsonPath("$.threats[0].probability").doesNotExist())
				.andExpect(jsonPath("$.threats[1].problem").value("Anden"))
				.andExpect(jsonPath("$.threats[1].probability").value(3));
	}

	@Test
	public void aCustomThreatCanBeReplacedThroughItsOwnResource() throws Exception {
		final int id = createAssessment("\"registered\": true");
		final String response = mockMvc.perform(post(ASSESSMENTS_URL + "/{id}/custom-threats", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Egen trussel\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int threatId = JsonPath.read(response, "$.id");
		flushAndClear();

		putThreat(id, "custom/" + threatId, "{ \"probability\": 2, \"problem\": \"Eget problem\" }", 204);
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[?(@.customThreatId == " + threatId + ")].problem").value(hasItem("Eget problem")))
				.andExpect(jsonPath("$.threats[?(@.customThreatId == " + threatId + ")].probability").value(hasItem(2)));
	}

	@Test
	public void theResourceOfASingleThreatRejectsWhatDoesNotFit() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		putThreat(id, "catalog/unknown", "{ }", 404);
		putThreat(id, "catalog/other-threat-1", "{ }", 404);
		putThreat(id, "custom/999999999", "{ }", 404);
		putThreat(id, "catalog/test-threat-1", "{ \"catalogThreatIdentifier\": \"test-threat-2\" }", 400);
		putThreat(id, "catalog/test-threat-1", "{ \"customThreatId\": 1 }", 400);
		putThreat(id, "catalog/test-threat-1", "{ \"probability\": 9 }", 400);
		putThreat(id, "catalog/test-threat-1", "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"probability\": 2 }", 204);
		mockMvc.perform(put(URL + "/catalog/test-threat-1", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void updateRejectsInvalidThreatsAndValues() throws Exception {
		final int id = createAssessment("\"registered\": true");
		flushAndClear();

		assertUpdateIsRejected(id, "{ \"probability\": 2 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"customThreatId\": 1 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"unknown\" }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"other-threat-1\" }");
		assertUpdateIsRejected(id, "{ \"customThreatId\": 999999999 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"probability\": 0 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"probability\": 5 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"confidentialityRegistered\": 9 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"method\": \"MITIGER\", \"residualRiskProbability\": 9 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"confidentialityOrganisation\": 2 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"integritySociety\": 2 }");
		assertUpdateIsRejected(id, "{ \"catalogThreatIdentifier\": \"test-threat-1\", \"authenticitySociety\": 2 }");
		mockMvc.perform(put(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threats\": [ { \"catalogThreatIdentifier\": \"test-threat-1\" }, { \"catalogThreatIdentifier\": \"test-threat-1\" } ] }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void anUnknownMethodIsRejectedWithTheValidValues() throws Exception {
		mockMvc.perform(put(URL, 1L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threats\": [ { \"catalogThreatIdentifier\": \"test-threat-1\", \"method\": \"MITIGATE\" } ] }"))
				.andDo(print()).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("Invalid value 'MITIGATE' for the field 'threats[0].method', valid values are [NONE, ACCEPT, AVOID, SHARE, MITIGER]"));
	}

	@Test
	public void externalRiskAssessmentsHaveNoThreats() throws Exception {
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"type\": \"SCENARIO\", \"externalLink\": \"https://confluence/risiko\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(put(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownRiskAssessmentGivesNotFound() throws Exception {
		mockMvc.perform(get(URL, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createAssessment(final String areas) throws Exception {
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Risikovurdering\", \"type\": \"SCENARIO\", %s, \"threatCatalogs\": [ { \"identifier\": \"%s\" } ] }".formatted(areas, CATALOG)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void putThreats(final int id, final String body) throws Exception {
		mockMvc.perform(put(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().isNoContent());
	}

	private void assertUpdateIsRejected(final int id, final String threat) throws Exception {
		mockMvc.perform(put(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threats\": [ " + threat + " ] }"))
				.andExpect(status().isBadRequest());
	}

	private void assertAssessmentColour(final int id, final String colour) throws Exception {
		mockMvc.perform(get(ASSESSMENTS_URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment").value(colour));
	}

	private void createCatalog(final String identifier, final String... threatIdentifiers) {
		final ThreatCatalog catalog = new ThreatCatalog();
		catalog.setIdentifier(identifier);
		catalog.setName("Katalog " + identifier);
		catalog.setHidden(false);
		catalog.setThreats(new ArrayList<>());
		long sortKey = 1;
		for (final String threatIdentifier : threatIdentifiers) {
			final ThreatCatalogThreat threat = new ThreatCatalogThreat();
			threat.setIdentifier(threatIdentifier);
			threat.setThreatCatalog(catalog);
			threat.setThreatType("Teknisk");
			threat.setDescription("Beskrivelse af " + threatIdentifier);
			threat.setSortKey(sortKey++);
			catalog.getThreats().add(threat);
		}
		threatCatalogDao.save(catalog);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}

	private void putThreat(final int id, final String path, final String body, final int expected) throws Exception {
		mockMvc.perform(put(URL + "/" + path, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().is(expected));
	}
}
