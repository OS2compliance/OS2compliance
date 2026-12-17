package dk.digitalidentity.controller.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetProductLink;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.service.AssetService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Every scenario ends with its 422, as the rejected change stays in the persistence context the test shares
@Transactional
@AutoConfigureMockMvc
public class AssetApiFieldOwnershipTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/assets/{id}";

	@Autowired private MockMvc mockMvc;
	@Autowired private ApiClientDao apiClientDao;
	@Autowired private AssetService assetService;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private UserDao userDao;
	@Autowired private ObjectMapper objectMapper;
	@PersistenceContext private EntityManager em;

	private String first;
	private String second;

	@BeforeEach
	public void setup() {
		first = apiClientDao.save(ApiClient.builder().name("Kildesystem").apiKey(UUID.randomUUID().toString()).build()).getApiKey();
		second = apiClientDao.save(ApiClient.builder().name("Andet kildesystem").apiKey(UUID.randomUUID().toString()).build()).getApiKey();
	}

	@Test
	public void aFieldMaintainedByOneApiKeyCanOnlyBeSentBackAsReadByAnother() throws Exception {
		final long id = assetService.create(newAsset()).getId();
		final ObjectNode claimed = read(id, first);
		claimed.put("description", "Fra kildesystemet").putArray("maintainedFields").add("description");
		update(id, first, claimed).andExpect(status().isNoContent());
		flush();

		final ObjectNode other = read(id, second);
		assertEquals(List.of("description"), texts(other.get("lockedFields")));
		update(id, second, other.put("name", "Omdøbt")).andExpect(status().isNoContent());
		flush();

		final ObjectNode claim = read(id, second);
		claim.putArray("maintainedFields").add("description");
		update(id, second, claim)
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.lockedFields").value(contains("description")));
	}

	@Test
	public void maintainedFieldsAreKeptWhenLeftOutAndReleasedWhenNotListed() throws Exception {
		final JsonNode created = objectMapper.readTree(mockMvc.perform(post("/api/v1/assets").header("ApiKey", first).contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Aktiv\", \"assetType\": { \"identifier\": \"%s\" }, \"maintainedFields\": [\"description\"] }"
								.formatted(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
		assertEquals("Kildesystem", created.get("createdBy").asText());
		final long id = created.get("id").asLong();

		final ObjectNode leftOut = read(id, first);
		leftOut.remove("maintainedFields");
		update(id, first, leftOut).andExpect(status().isNoContent());
		flush();
		final ObjectNode kept = read(id, first);
		assertEquals(List.of("description"), texts(kept.get("maintainedFields")));

		kept.putArray("maintainedFields");
		update(id, first, kept).andExpect(status().isNoContent());
		flush();
		assertTrue(read(id, second).get("lockedFields").isEmpty());
	}

	@Test
	public void kitosFieldsAreLockedForEveryApiKey() throws Exception {
		final User formerOwner = userDao.save(User.builder().active(false).uuid(UUID.randomUUID().toString()).userId("tidligere").name("Tidligere ejer").build());
		final Asset asset = newAsset();
		asset.setActive(true);
		asset.getResponsibleUsers().add(formerOwner);
		addProperty(asset, KitosConstants.KITOS_UUID_PROPERTY_KEY);
		addProperty(asset, KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY);
		final long id = assetService.create(asset).getId();

		// Sent back as read, but without the properties that tell it comes from OS2kitos
		final ObjectNode read = read(id, first);
		read.putArray("properties");
		update(id, first, read).andExpect(status().isNoContent());
		flush();

		final ObjectNode relinked = read(id, first);
		relinked.putArray("properties").addObject().put("key", KitosConstants.KITOS_UUID_PROPERTY_KEY).put("value", UUID.randomUUID().toString());
		update(id, first, relinked).andExpect(status().isBadRequest());

		final ObjectNode again = read(id, first);
		assertEquals(List.of("description", "systemOwners", "responsibleUsers", "operationResponsibleUsers", "supplier", "active", "aiStatus",
				"contractDate", "contractTermination", "terminationNotice", "productLinks"), texts(again.get("lockedFields")));
		again.put("active", false).putArray("systemOwners");
		// OS2kitos writes the name, though it is not locked
		again.putArray("maintainedFields").add("name");
		update(id, first, again)
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.lockedFields").value(contains("name", "systemOwners", "active")));
	}

	@Test
	public void aProductLinkStoredWithoutSchemeCanBeSentBackUnchanged() throws Exception {
		final Asset asset = newAsset();
		addProperty(asset, KitosConstants.KITOS_UUID_PROPERTY_KEY);
		addProperty(asset, KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY);
		asset.getProductLinks().add(new AssetProductLink(null, "produkt.example", "Produktside", asset));
		final long id = assetService.create(asset).getId();
		em.flush();
		// stored as links were before https:// was added on save
		em.createNativeQuery("UPDATE assets_product_links SET url = 'produkt.example' WHERE asset_id = ?1").setParameter(1, id).executeUpdate();
		em.clear();

		update(id, first, read(id, first)).andExpect(status().isNoContent());
		flush();
		assertEquals("Produktside", assetService.get(id).orElseThrow().getProductLinks().getFirst().getName());
	}

	@Test
	public void anUnknownMaintainedFieldIsAnsweredWithTheNamesTheApiReads() throws Exception {
		mockMvc.perform(post("/api/v1/assets").header("ApiKey", first).contentType(MediaType.APPLICATION_JSON)
						.content("{ \"maintainedFields\": [\"systemOwner\"] }"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value(containsString("valid values are [name, assetType, description, systemOwners, ")));
	}

	@Test
	public void responsibilityIsTransferredOnlyByTheApiKeyMaintainingTheSystemOwners() throws Exception {
		final User from = userDao.save(User.builder().active(true).uuid(UUID.randomUUID().toString()).userId("fra").name("Fra").build());
		final User to = userDao.save(User.builder().active(true).uuid(UUID.randomUUID().toString()).userId("til").name("Til").build());
		final Asset asset = newAsset();
		asset.getResponsibleUsers().add(from);
		final long id = assetService.create(asset).getId();
		final Asset unlinked = newAsset();
		unlinked.getResponsibleUsers().add(from);
		addProperty(unlinked, KitosConstants.X_KITOS_USAGE_UUID_PROPERTY_KEY);
		final long unlinkedId = assetService.create(unlinked).getId();
		final ObjectNode claimed = read(id, first);
		claimed.putArray("maintainedFields").add("systemOwners");
		update(id, first, claimed).andExpect(status().isNoContent());
		flush();

		final String transfer = "{ \"transferFrom\": \"%s\", \"transferTo\": \"%s\", \"relatableIds\": [ %d, %d ] }".formatted(from.getUuid(), to.getUuid(), id, unlinkedId);
		// OS2kitos no longer synchronizes the unlinked asset, so the transfer is the only way to change its system owners
		mockMvc.perform(post("/api/v1/responsibilities/transfer").header("ApiKey", second).contentType(MediaType.APPLICATION_JSON).content(transfer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.skipped[0].reason").value(containsString("Kildesystem")))
				.andExpect(jsonPath("$.transferred[*].id").value(contains((int) unlinkedId)));
		flush();
		mockMvc.perform(post("/api/v1/responsibilities/transfer").header("ApiKey", first).contentType(MediaType.APPLICATION_JSON).content(transfer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.transferred[0].id").value(id));
	}

	private ObjectNode read(final long id, final String apiKey) throws Exception {
		return (ObjectNode) objectMapper.readTree(mockMvc.perform(get(URL, id).header("ApiKey", apiKey))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
	}

	private ResultActions update(final long id, final String apiKey, final ObjectNode asset) throws Exception {
		return mockMvc.perform(put(URL, id).header("ApiKey", apiKey).contentType(MediaType.APPLICATION_JSON).content(asset.toString()));
	}

	private void flush() {
		em.flush();
		em.clear();
	}

	private static List<String> texts(final JsonNode array) {
		final List<String> texts = new ArrayList<>();
		array.forEach(node -> texts.add(node.asText()));
		return texts;
	}

	private static void addProperty(final Asset asset, final String key) {
		final Property property = new Property();
		property.setKey(key);
		property.setValue(UUID.randomUUID().toString());
		property.setEntity(asset);
		asset.getProperties().add(property);
	}

	private Asset newAsset() {
		final Asset asset = new Asset();
		asset.setName("Aktiv");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		return asset;
	}
}
