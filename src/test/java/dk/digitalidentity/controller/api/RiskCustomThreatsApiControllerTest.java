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
 * Integration tests for {@link RiskCustomThreatsApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RiskCustomThreatsApiControllerTest extends BaseIntegrationTest {
	private static final String ASSESSMENTS_URL = "/api/v1/risk-assessments";
	private static final String THREATS_URL = "/api/v1/risk-assessments/{id}/threats";
	private static final String URL = "/api/v1/risk-assessments/{id}/custom-threats";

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
	public void aCustomThreatCanBeCreatedAnsweredUpdatedAndDeleted() throws Exception {
		final int assessmentId = createAssessment();
		flushAndClear();

		final String response = mockMvc.perform(post(URL, assessmentId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threatType\": \"Organisatorisk\", \"description\": \"Nøglepersonen holder op\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.threatType").value("Organisatorisk"))
				.andExpect(jsonPath("$.description").value("Nøglepersonen holder op"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int threatId = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(get(THREATS_URL, assessmentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats.length()").value(1))
				.andExpect(jsonPath("$.threats[0].customThreatId").value(threatId))
				.andExpect(jsonPath("$.threats[0].description").value("Nøglepersonen holder op"));

		mockMvc.perform(put(THREATS_URL, assessmentId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threats\": [ { \"customThreatId\": %d, \"probability\": 3, \"confidentialityRegistered\": 4 } ] }".formatted(threatId)))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(THREATS_URL, assessmentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].probability").value(3));
		assertAssessmentColour(assessmentId, "RED");

		mockMvc.perform(put(URL + "/{threatId}", assessmentId, threatId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threatType\": \"Teknisk\", \"description\": \"Rettet beskrivelse\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(THREATS_URL, assessmentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats[0].description").value("Rettet beskrivelse"))
				.andExpect(jsonPath("$.threats[0].probability").value(3));

		mockMvc.perform(delete(URL + "/{threatId}", assessmentId, threatId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(THREATS_URL, assessmentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.threats").isEmpty());
		mockMvc.perform(get(ASSESSMENTS_URL + "/{id}", assessmentId).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment").doesNotExist());
	}

	@Test
	public void aCustomThreatNeedsADescription() throws Exception {
		final int assessmentId = createAssessment();
		flushAndClear();

		mockMvc.perform(post(URL, assessmentId)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"threatType\": \"Teknisk\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void unknownCustomThreatGivesNotFound() throws Exception {
		final int assessmentId = createAssessment();
		flushAndClear();

		mockMvc.perform(put(URL + "/{threatId}", assessmentId, 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{threatId}", assessmentId, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void externalRiskAssessmentsHaveNoCustomThreats() throws Exception {
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ekstern\", \"type\": \"SCENARIO\", \"externalLink\": \"https://confluence/risiko\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		final int id = JsonPath.read(response, "$.id");
		flushAndClear();

		mockMvc.perform(post(URL, id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Trussel\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownRiskAssessmentGivesNotFound() throws Exception {
		mockMvc.perform(post(URL, 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"description\": \"Trussel\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createAssessment() throws Exception {
		final String response = mockMvc.perform(post(ASSESSMENTS_URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Risikovurdering\", \"type\": \"SCENARIO\", \"registered\": true }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void assertAssessmentColour(final int id, final String colour) throws Exception {
		mockMvc.perform(get(ASSESSMENTS_URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.assessment").value(colour));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
