package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The API documents these fields as optional, so leaving them out must not fail the create.
 */
@Transactional
@AutoConfigureMockMvc
public class ApiCreateMinimalTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@MockitoBean private ApiClientService apiClientService;
	@Autowired private UserDao userDao;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void assetWithoutSupplier() throws Exception {
		mockMvc.perform(post("/api/v1/assets").header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Aktiv uden leverandør\", \"assetType\": { \"identifier\": \"asset-type-it-system-123456\" } }"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.active").value(true));
	}

	@Test
	public void supplierWithoutProperties() throws Exception {
		final User responsible = userDao.save(User.builder().active(true).uuid(UUID.randomUUID().toString())
				.userId("ansvarlig").name("Anna Ansvarlig").build());
		mockMvc.perform(post("/api/v1/suppliers").header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Leverandør\", \"status\": \"READY\", \"responsibleUser\": { \"uuid\": \"%s\" } }"
								.formatted(responsible.getUuid())))
				.andExpect(status().isCreated());
	}
}
