package dk.digitalidentity.controller.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
	@Autowired private UserDao userDao;
	@Autowired private OrganisationUnitDao organisationUnitDao;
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
		final Asset asset = newAsset("Aktiv uden tilsynsmodel");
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

	@Test
	public void create_takesActiveAiStatusAndOperationResponsible() throws Exception {
		final User owner = saveUser("ejer", true);
		final User operator = saveUser("drift", true);

		final JsonNode created = create("""
				"systemOwners": [{ "uuid": "%s" }], "operationResponsibleUsers": [{ "uuid": "%s" }], "active": false, "aiStatus": "YES\""""
				.formatted(owner.getUuid(), operator.getUuid()));

		assertEquals(List.of(operator.getUuid()), created.get("operationResponsibleUsers").findValuesAsText("uuid"));
		assertFalse(created.get("active").asBoolean());
		assertEquals("YES", created.get("aiStatus").asText());
		// The system owners used to be copied in as operation responsible
		assertTrue(create("\"systemOwners\": [{ \"uuid\": \"%s\" }]".formatted(owner.getUuid())).get("operationResponsibleUsers").isEmpty());
	}

	private JsonNode create(final String fields) throws Exception {
		return objectMapper.readTree(mockMvc.perform(post("/api/v1/assets").header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Aktiv\", \"assetType\": { \"identifier\": \"%s\" }, %s }"
								.formatted(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID, fields)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
	}

	@Test
	public void update_changesActiveAiStatusOperationResponsibleAndDepartmentsOnlyWhenSent() throws Exception {
		final User operator = saveUser("drift", false);
		final User newOperator = saveUser("ny-drift", true);
		final Asset asset = newAsset("Aktiv");
		asset.setActive(true);
		asset.setAiStatus(ContainsAITechnologyEnum.YES);
		asset.getOperationResponsibleUsers().add(operator);
		asset.setDepartments(new ArrayList<>(List.of(saveDepartment())));
		final long id = assetService.create(asset).getId();
		em.flush();

		update(id, "");
		final Asset kept = assetService.get(id).orElseThrow();
		assertTrue(kept.isActive());
		assertEquals(ContainsAITechnologyEnum.YES, kept.getAiStatus());
		assertEquals(1, kept.getOperationResponsibleUsers().size());
		assertEquals(1, kept.getDepartments().size());

		// The deactivated operator is sent back as read and must stay
		update(id, """
				, "active": false, "aiStatus": "NO", "operationResponsibleUsers": [{ "uuid": "%s" }, { "uuid": "%s" }], "departments": []"""
				.formatted(operator.getUuid(), newOperator.getUuid()));
		final Asset changed = assetService.get(id).orElseThrow();
		assertFalse(changed.isActive());
		assertEquals(ContainsAITechnologyEnum.NO, changed.getAiStatus());
		assertEquals(Set.of(operator.getUuid(), newOperator.getUuid()),
				changed.getOperationResponsibleUsers().stream().map(User::getUuid).collect(Collectors.toSet()));
		assertTrue(changed.getDepartments().isEmpty());
	}

	private void update(final long id, final String extraFields) throws Exception {
		final int version = assetService.get(id).orElseThrow().getVersion();
		mockMvc.perform(put(URL, id).header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"name\": \"Aktiv\", \"assetType\": { \"identifier\": \"%s\" }, \"properties\": []%s }"
								.formatted(version, Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID, extraFields)))
				.andExpect(status().isNoContent());
		em.flush();
		em.clear();
	}

	private Asset newAsset(final String name) {
		final Asset asset = new Asset();
		asset.setName(name);
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		return asset;
	}

	private User saveUser(final String userId, final boolean active) {
		return userDao.save(User.builder().active(active).uuid(UUID.randomUUID().toString()).userId(userId).name(userId).build());
	}

	private OrganisationUnit saveDepartment() {
		return organisationUnitDao.save(OrganisationUnit.builder().uuid(UUID.randomUUID().toString()).name("Forvaltning").active(true).build());
	}
}
