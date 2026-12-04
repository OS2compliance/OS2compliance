package dk.digitalidentity.service;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.dao.grid.AssetGridDao;
import dk.digitalidentity.exception.ChoiceValueException;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.grid.AssetGrid;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@Transactional
public class AssetCategoryTest extends BaseIntegrationTest {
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
	@Autowired
	private AssetGridDao assetGridDao;
	@PersistenceContext
	private EntityManager em;

	private User owner;

	@BeforeEach
	void setUp() {
		final User user = new User();
		user.setName("Systemejer");
		user.setActive(true);
		owner = userDao.save(user);
	}

	@Test
	public void listComesWithTheFourOriginalValuesInTheOrderTheOverviewSortedThem() {
		final ChoiceList list = choiceService.getAssetCategoryChoiceList();

		assertThat(list.isCustomizable()).isTrue();
		assertThat(choiceService.getAssetCategories())
				.extracting(ChoiceValue::getIdentifier, ChoiceValue::getCaption, ChoiceValue::isEditable)
				.startsWith(
						tuple("asset-category-green-123456", "Grøn", false),
						tuple("asset-category-yellow-123456", "Gul", false),
						tuple("asset-category-red-123456", "Rød", false),
						tuple("asset-category-white-123456", "Hvid", false));
	}

	@Test
	public void setsTheOriginalCategoriesByTheirApiNames() {
		final Asset asset = asset("Aktiv", null);

		assetService.setAssetCategory("RED", asset);

		assertThat(asset.getAssetCategory().getIdentifier()).isEqualTo("asset-category-red-123456");
	}

	@Test
	public void originalCategoryIsStillFoundByApiNameAfterBeingRenamed() {
		final ChoiceValue green = category("green");
		green.setCaption("Lav risiko");
		choiceValueDao.save(green);
		final Asset asset = asset("Aktiv", null);

		assetService.setAssetCategory("GREEN", asset);

		assertThat(asset.getAssetCategory()).isEqualTo(green);
	}

	@Test
	public void setsOtherCategoriesByName() {
		final ChoiceValue blue = customCategory("Blå");
		final Asset asset = asset("Aktiv", null);

		assetService.setAssetCategory("blå", asset);

		assertThat(asset.getAssetCategory()).isEqualTo(blue);
	}

	@Test
	public void rejectsUnknownNames() {
		final Asset asset = asset("Aktiv", null);

		assertThatThrownBy(() -> assetService.setAssetCategory("Findes ikke", asset))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	public void noValueClearsTheCategory() {
		final Asset asset = asset("Aktiv", category("green"));

		assetService.setAssetCategory(null, asset);
		assertThat(asset.getAssetCategory()).isNull();

		asset.setAssetCategory(category("red"));
		assetService.setAssetCategory("  ", asset);
		assertThat(asset.getAssetCategory()).isNull();
	}

	@Test
	public void submittedCategoryMustBelongToTheCategoryList() {
		final ChoiceValue assetType = choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow();

		assertThat(assetService.validAssetCategory(null)).isNull();
		assertThat(assetService.validAssetCategory(category("yellow"))).isEqualTo(category("yellow"));
		assertThatThrownBy(() -> assetService.validAssetCategory(assetType))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	public void categoryInUseIsReported() {
		final ChoiceValue yellow = category("yellow");
		final ChoiceValue blue = customCategory("Blå");
		asset("Aktiv", yellow);

		assertThat(assetService.isInUseOnAssets(yellow.getId())).isTrue();
		assertThat(assetService.isInUseOnAssets(blue.getId())).isFalse();
	}

	@Test
	public void categoryInUseCannotBeDeletedFromTheList() {
		final ChoiceValue blue = customCategory("Blå");
		asset("Aktiv", blue);
		em.clear();

		final ChoiceList list = choiceService.getAssetCategoryChoiceList();
		final ChoiceValue reloaded = choiceValueDao.findById(blue.getId()).orElseThrow();

		assertThatThrownBy(() -> choiceService.deleteValue(list, reloaded))
				.isInstanceOfSatisfying(ChoiceValueException.class,
						e -> assertThat(e.getReason()).isEqualTo(ChoiceValueException.Reason.IN_USE));
	}

	@Test
	public void overviewSortsByTheOrderOfTheValuesInTheList() {
		asset("Kategoritest rød", category("red"));
		asset("Kategoritest grøn", category("green"));
		asset("Kategoritest gul", category("yellow"));
		asset("Kategoritest uden", null);

		final Page<AssetGrid> page = assetGridDao.findAllWithColumnSearch(
				Map.of("name", "Kategoritest"),
				PageRequest.of(0, 50, Sort.by("assetCategoryOrder")),
				AssetGrid.class);

		assertThat(page.getContent())
				.extracting(AssetGrid::getName, AssetGrid::getAssetCategory)
				.containsExactly(
						tuple("Kategoritest grøn", "Grøn"),
						tuple("Kategoritest gul", "Gul"),
						tuple("Kategoritest rød", "Rød"),
						tuple("Kategoritest uden", null));
	}

	private ChoiceValue category(final String color) {
		return choiceValueDao.findByIdentifier("asset-category-" + color + "-123456").orElseThrow();
	}

	private ChoiceValue customCategory(final String caption) {
		return choiceService.createValue(choiceService.getAssetCategoryChoiceList(),
				"asset-category-test-" + caption, caption, null);
	}

	private Asset asset(final String name, final ChoiceValue category) {
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");

		final Asset asset = new Asset();
		asset.setName(name);
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setAssetCategory(category);
		asset.setSupplier(supplierDao.save(supplier));
		asset.getResponsibleUsers().add(owner);
		final Asset saved = assetService.create(asset);
		em.flush();
		return saved;
	}
}
