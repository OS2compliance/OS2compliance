package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.service.ApiClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link AssetTiaApiController}. An asset with a TIA takes a lot of data to create,
 * so only what is rejected is tested here. Accepting and unaccepting are tested in Swagger.
 */
@Transactional
@AutoConfigureMockMvc
public class AssetTiaApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/assets/{id}/tia";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void unknownAssetsGiveNotFound() throws Exception {
		mockMvc.perform(get(URL, 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(post(URL + "/accept", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"acceptedBy\": { \"uuid\": \"findes-ikke\" } }"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(post(URL + "/unaccept", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void acceptRequiresTheUserWhoAccepts() throws Exception {
		mockMvc.perform(post(URL + "/accept", 999999999L)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"comment\": \"Uden bruger\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
	}
}
