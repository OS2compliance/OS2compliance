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
 * Integration tests for {@link RiskAssessmentStatusApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class RiskAssessmentStatusApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/risk-assessments";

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
	public void aRiskAssessmentCanBeOptedOutOfAndInAgain() throws Exception {
		final int id = createAssessment();
		flushAndClear();

		setHidden(id, true);
		assertHidden(id, true);
		// Sending the same value again changes nothing
		setHidden(id, true);
		assertHidden(id, true);
		setHidden(id, false);
		assertHidden(id, false);
	}

	@Test
	public void theValueIsRequired() throws Exception {
		final int id = createAssessment();
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}/hidden", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void unknownAndDeletedRiskAssessmentsGiveNotFound() throws Exception {
		mockMvc.perform(put(URL + "/{id}/hidden", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hidden\": true }"))
				.andDo(print()).andExpect(status().isNotFound());

		final int id = createAssessment();
		flushAndClear();
		mockMvc.perform(delete(URL + "/{id}", id).header("ApiKey", "dummy")).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(put(URL + "/{id}/hidden", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hidden\": true }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private int createAssessment() throws Exception {
		final String response = mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Scenarie\", \"type\": \"SCENARIO\", \"registered\": true }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.id");
	}

	private void setHidden(final int id, final boolean hidden) throws Exception {
		mockMvc.perform(put(URL + "/{id}/hidden", id)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"hidden\": " + hidden + " }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
	}

	private void assertHidden(final int id, final boolean hidden) throws Exception {
		mockMvc.perform(get(URL + "/{id}", id).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.hidden").value(hidden));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
