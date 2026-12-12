package dk.digitalidentity.controller.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.AssetService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class AssetApiRoundTripTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/assets/{id}";

	@Autowired private MockMvc mockMvc;
	@MockitoBean private ApiClientService apiClientService;
	@Autowired private AssetService assetService;
	@Autowired private SupplierDao supplierDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private ObjectMapper objectMapper;
	@PersistenceContext private EntityManager em;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	// A client updates by sending back what it read, so that must not fail or lose what the API does not carry.
	@Test
	public void assetSentBackAsRead_keepsTheSubSupplierDetails() throws Exception {
		final Supplier subSupplier = new Supplier();
		subSupplier.setName("Underleverandør");
		final Supplier dropped = new Supplier();
		dropped.setName("Underleverandør der fjernes");
		final Asset asset = new Asset();
		asset.setName("Aktiv uden tilsynsmodel");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.getSuppliers().add(AssetSupplierMapping.builder().asset(asset).supplier(supplierDao.save(subSupplier))
				.service("Drift").acceptanceBasis("Standardkontraktbestemmelser").build());
		asset.getSuppliers().add(AssetSupplierMapping.builder().asset(asset).supplier(supplierDao.save(dropped)).build());
		final long id = assetService.create(asset).getId();
		em.flush();

		final ObjectNode read = (ObjectNode) objectMapper.readTree(mockMvc.perform(get(URL, id).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
		final ArrayNode subSuppliers = (ArrayNode) read.get("subSuppliers");
		subSuppliers.remove(subSuppliers.get(0).path("id").asLong() == dropped.getId() ? 0 : 1);
		mockMvc.perform(put(URL, id).header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON).content(read.toString()))
				.andExpect(status().isNoContent());
		em.flush();
		em.clear();

		final List<AssetSupplierMapping> left = assetService.get(id).orElseThrow().getSuppliers();
		assertEquals(1, left.size());
		final AssetSupplierMapping kept = left.get(0);
		assertEquals("Drift", kept.getService());
		assertEquals("Standardkontraktbestemmelser", kept.getAcceptanceBasis());
	}
}
