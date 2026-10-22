package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.service.ApiClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
public class DataModelApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/datamodel/er-diagram";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void requiresApiKey() throws Exception {
		mockMvc.perform(get(URL))
				.andExpect(status().isUnauthorized());
	}

	@Test
	public void returnsWholeModelWithColumns() throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(content().string(startsWith("erDiagram")))
				.andExpect(content().string(containsString("tasks {")));
	}

	@Test
	public void returnsFocusedDiagram() throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy").queryParam("entity", "tasks").queryParam("depth", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("tasks {")));
	}

	@Test
	public void unknownEntityGivesNotFound() throws Exception {
		mockMvc.perform(get(URL).header("ApiKey", "dummy").queryParam("entity", "does-not-exist"))
				.andExpect(status().isNotFound());
	}
}
