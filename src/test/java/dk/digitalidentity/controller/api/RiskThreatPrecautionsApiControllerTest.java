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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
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
 * Integration tests for {@link RiskThreatPrecautionsApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RiskThreatPrecautionsApiControllerTest extends BaseIntegrationTest {
	private static final String ASSESSMENTS_URL = "/api/v1/risk-assessments";
	private static final String URL = "/api/v1/risk-assessments/{id}/threats/precautions";
	private static final String THREATS_URL = "/api/v1/risk-assessments/{id}/threats";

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
	public void thePrecautionsOfAThreatAreReplaced() throws Exception {
		final int assessment = createAssessmentWithCatalogThreat("test-precautions", "t1");
		final int first = createPrecaution("Første foranstaltning");
		final int second = createPrecaution("Anden foranstaltning");
		flushAndClear();

		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ %d, %d ] }".formatted(first, second), 204);
		flushAndClear();
		mockMvc.perform(get(THREATS_URL, assessment).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[?(@.catalogThreatIdentifier == 't1')].precautionIds[*]", containsInAnyOrder(first, second)));

		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ %d ] }".formatted(second), 204);
		flushAndClear();
		mockMvc.perform(get(THREATS_URL, assessment).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[?(@.catalogThreatIdentifier == 't1')].precautionIds[*]", contains(second)));

		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ ] }", 204);
		flushAndClear();
		mockMvc.perform(get(THREATS_URL, assessment).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[?(@.catalogThreatIdentifier == 't1')].precautionIds[*]").isEmpty());
	}

	@Test
	public void aCustomThreatCanHavePrecautionsToo() throws Exception {
		final int assessment = createAssessmentWithCatalogThreat("test-custom-precautions", "t1");
		final int precaution = createPrecaution("En foranstaltning");
		final String response = mockMvc.perform(post(ASSESSMENTS_URL + "/{id}/custom-threats", assessment)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Egen trussel\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int threatId = JsonPath.read(response, "$.id");
		flushAndClear();

		putPrecautions(assessment, "{ \"customThreatId\": %d, \"precautionIds\": [ %d ] }".formatted(threatId, precaution), 204);
		flushAndClear();
		mockMvc.perform(get(THREATS_URL, assessment).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[?(@.customThreatId == " + threatId + ")].precautionIds[*]", contains(precaution)));
	}

	@Test
	public void invalidRequestsAreRejected() throws Exception {
		final int assessment = createAssessmentWithCatalogThreat("test-invalid-precautions", "t1");
		createCatalogWithThreat("test-other-catalog", "other-threat");
		final int precaution = createPrecaution("En foranstaltning");
		final int deleted = createPrecaution("Slettet foranstaltning");
		flushAndClear();
		mockMvc.perform(delete("/api/v1/precautions/{id}", deleted).header("ApiKey", "dummy")).andExpect(status().isNoContent());
		flushAndClear();

		putPrecautions(assessment, "{ \"precautionIds\": [ %d ] }".formatted(precaution), 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"customThreatId\": 1, \"precautionIds\": [ ] }", 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\" }", 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ null ] }", 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ 999999999 ] }", 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ %d ] }".formatted(deleted), 400);
		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"other-threat\", \"precautionIds\": [ %d ] }".formatted(precaution), 400);
		putPrecautions(assessment, "{ \"customThreatId\": 999999999, \"precautionIds\": [ %d ] }".formatted(precaution), 400);
		putPrecautions(999999999, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ ] }", 404);
	}

	@Test
	public void externalRiskAssessmentsHaveNoThreats() throws Exception {
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"type\": \"SCENARIO\", \"externalLink\": \"https://confluence/risiko\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int assessment = JsonPath.read(response, "$.id");
		flushAndClear();

		putPrecautions(assessment, "{ \"catalogThreatIdentifier\": \"t1\", \"precautionIds\": [ ] }", 404);
	}

	private int createAssessmentWithCatalogThreat(final String catalog, final String threat) throws Exception {
		createCatalogWithThreat(catalog, threat);
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Risikovurdering\", \"type\": \"SCENARIO\", \"registered\": true, \"threatCatalogs\": [ { \"identifier\": \"%s\" } ] }".formatted(catalog)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void createCatalogWithThreat(final String catalog, final String threat) throws Exception {
		mockMvc.perform(post("/api/v1/threat-catalogs")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"%s\", \"name\": \"Katalog %s\" }".formatted(catalog, catalog)))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/threat-catalogs/{identifier}/threats", catalog)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"%s\", \"threatType\": \"Teknisk\", \"description\": \"Trussel %s\" }".formatted(threat, threat)))
				.andExpect(status().isCreated());
	}

	private int createPrecaution(final String name) throws Exception {
		final String response = mockMvc.perform(post("/api/v1/precautions")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"" + name + "\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void putPrecautions(final int assessment, final String body, final int expected) throws Exception {
		mockMvc.perform(put(URL, assessment)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andDo(print()).andExpect(status().is(expected));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
