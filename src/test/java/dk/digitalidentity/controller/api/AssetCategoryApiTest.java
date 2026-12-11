package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests of the category in {@link AssetApiController}. The API keeps GREEN, YELLOW, WHITE and RED
 * as valid values and addresses every other category by its name.
 */
@Transactional
@AutoConfigureMockMvc
public class AssetCategoryApiTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/assets/{id}";
	private static final String SUPERVISORY_MODEL = "supervision-model-selfcontrol-123456";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private AssetService assetService;
	@Autowired
	private ChoiceService choiceService;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private SupplierDao supplierDao;
	@Autowired
	private UserDao userDao;
	@PersistenceContext
	private EntityManager em;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void readsTheOriginalCategoriesByApiNameAlsoWhenRenamed() throws Exception {
		final ChoiceValue green = category("green");
		final Asset asset = asset(green);

		mockMvc.perform(get(URL, asset.getId()).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assetCategory").value("GREEN"));

		green.setCaption("Lav risiko");
		choiceValueDao.save(green);

		mockMvc.perform(get(URL, asset.getId()).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assetCategory").value("GREEN"));
	}

	@Test
	public void readsOtherCategoriesByName() throws Exception {
		final Asset asset = asset(customCategory("Blå"));

		mockMvc.perform(get(URL, asset.getId()).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assetCategory").value("Blå"));
	}

	@Test
	public void leavesOutTheCategoryWhenThereIsNone() throws Exception {
		final Asset asset = asset(null);

		mockMvc.perform(get(URL, asset.getId()).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assetCategory").doesNotExist());
	}

	@Test
	public void updatesWithTheOriginalApiNames() throws Exception {
		final Asset asset = asset(null);

		update(asset, "YELLOW").andExpect(status().isNoContent());

		assertThat(asset.getAssetCategory().getIdentifier()).isEqualTo("asset-category-yellow-123456");
	}

	@Test
	public void updatesWithTheNameOfAnotherCategory() throws Exception {
		final ChoiceValue blue = customCategory("Blå");
		final Asset asset = asset(null);

		update(asset, "Blå").andExpect(status().isNoContent());

		assertThat(asset.getAssetCategory()).isEqualTo(blue);
	}

	@Test
	public void rejectsAnUnknownCategory() throws Exception {
		final Asset asset = asset(category("green"));

		update(asset, "Findes ikke").andExpect(status().isBadRequest());
	}

	@Test
	public void updateWithoutCategoryClearsIt() throws Exception {
		final Asset asset = asset(category("green"));

		update(asset, null).andExpect(status().isNoContent());

		assertThat(asset.getAssetCategory()).isNull();
	}

	private org.springframework.test.web.servlet.ResultActions update(final Asset asset, final String category) throws Exception {
		final String categoryJson = category == null ? "" : ", \"assetCategory\": \"%s\"".formatted(category);
		return mockMvc.perform(put(URL, asset.getId())
				.header("ApiKey", "dummy")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
                {
                    "version": %d,
                    "name": "Aktiv",
                    "systemOwners": [],
                    "assetType": { "identifier": "%s" },
                    "supervisoryModel": { "identifier": "%s" },
                    "properties": []%s
                }
                """.formatted(asset.getVersion(), Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID, SUPERVISORY_MODEL, categoryJson)));
	}

	private ChoiceValue category(final String color) {
		return choiceValueDao.findByIdentifier("asset-category-" + color + "-123456").orElseThrow();
	}

	private ChoiceValue customCategory(final String caption) {
		return choiceService.createValue(choiceService.getAssetCategoryChoiceList(),
				"asset-category-test-" + caption, caption, null);
	}

	private Asset asset(final ChoiceValue category) {
		final User user = new User();
		user.setName("Systemejer");
		user.setActive(true);

		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");

		final Asset asset = new Asset();
		asset.setName("Aktiv");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setAssetCategory(category);
		asset.setSupplier(supplierDao.save(supplier));
		asset.getResponsibleUsers().add(userDao.save(user));
		final Asset saved = assetService.create(asset);
		em.flush();
		return saved;
	}
}
