package dk.digitalidentity.controller.mvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.ArchiveDuty;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.AssetFieldOwnershipService;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.FieldVisibilityService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.integration.kitos.KitosConstants;

/**
 * A hidden field is rendered with d-none, not left out: its input must still be in the form with the stored value,
 * otherwise formEdit would save it as empty.
 */
@Transactional
@AutoConfigureMockMvc
public class AssetViewFieldVisibilityTest extends BaseIntegrationTest {
	// the row that holds the description textarea, up to the textarea itself
	private static final String DESCRIPTION_ROW = "(?s).*<div class=\"row mb-3%s\" data-field=\"description\">\\s*<label for=\"description\".*?<textarea[^>]*name=\"description\"[^>]*>Gemt beskrivelse</textarea>.*";

	@Autowired private MockMvc mockMvc;
	@Autowired private AssetService assetService;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private FieldVisibilityService fieldVisibilityService;
	@Autowired private ChoiceService choiceService;
	@Autowired private SettingsService settingsService;
	@Autowired private ApiClientDao apiClientDao;
	@Autowired private AssetFieldOwnershipService assetFieldOwnershipService;
	@Autowired private UserDao userDao;

	private static final String TEST_USER_UUID = "ff6fc101-aeb2-486e-8d39-5d8e718abdec";

	@Test
	public void hiddenFieldIsRenderedHiddenWithItsValue() throws Exception {
		final Asset asset = persistAsset();
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("description"));

		mockMvc.perform(get("/assets/{id}", asset.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern(String.format(DESCRIPTION_ROW, " d-none"))));
	}

	@Test
	public void shownFieldIsRenderedAsBefore() throws Exception {
		final Asset asset = persistAsset();
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of());

		mockMvc.perform(get("/assets/{id}", asset.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern(String.format(DESCRIPTION_ROW, ""))))
				.andExpect(content().string(not(matchesPattern("(?s).*class=\"row mb-3 d-none\".*"))));
	}

	@Test
	public void onlyTheFieldAnApiClientMaintainsIsMarkedAndLocked() throws Exception {
		final Asset asset = persistAsset();
		final ApiClient client = apiClientDao.save(ApiClient.builder().name("Kildesystem").apiKey(UUID.randomUUID().toString()).build());
		assetFieldOwnershipService.maintain(asset, client.getId(), Set.of(OwnableAssetField.DESCRIPTION));

		mockMvc.perform(get("/assets/{id}", asset.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("const lockedFields = [\"description\"];")))
				.andExpect(content().string(matchesPattern("(?s).*<label for=\"description\"[^>]*>(?:(?!</label>).)*title=\"Vedligeholdes i Kildesystem – rettes dér\".*?</label>.*")));
	}

	@Test
	public void dataProcessingAndOversightFieldsAreHidden() throws Exception {
		final Asset asset = persistAsset();
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("dataProcessingAgreementStatus", "accessWhoIdentifiers"));

		mockMvc.perform(get("/assets/{id}", asset.getId()))
				.andExpect(status().isOk())
				// Databehandling: the rows of the shared data processing fragment
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"d-none\">\\s*<td>Hvem har adgang til personoplysningerne</td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"d-none\">\\s*<td>Er der indgået en databehandleraftale</td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr>\\s*<td>Hvor mange har adgang til personoplysningerne</td>.*")))
				// Tilsyn: the same agreement field hides its column header and cell, the select still posts
				.andExpect(content().string(matchesPattern("(?s).*<th class=\"col-lg-1 d-none\">Er der indgået en databehandleraftale</th>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<td class=\"d-none\">\\s*<select[^>]*name=\"dataProcessingAgreementStatus\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<th class=\"col-lg-1\">Næste tilsyn</th>.*")));
	}

	@Test
	public void dpiaAndTiaFieldsAreHidden() throws Exception {
		final Asset asset = persistAsset();
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("dpiaOptOutReason", "tiaAccessType", "tiaForwardInformationToOtherSuppliers", "tiaConclusion"));

		mockMvc.perform(get("/assets/{id}", asset.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"mb-3 d-none\">\\s*<label for=\"dpiaOptOutText\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"d-none\">\\s*<td>Hvilken adgang gives til data</td>.*")))
				// the detail row keeps its collapse class next to d-none
				.andExpect(content().string(matchesPattern("(?s).*<tr id=\"details\" class=\"collapse d-none\">.*")))
				.andExpect(content().string(matchesPattern("(?s).*<td colspan=\"2\" class=\"d-none\">\\s*<textarea[^>]*name=\"tia.conclusion\".*")))
				// shown and locked fields are untouched
				.andExpect(content().string(matchesPattern("(?s).*<tr>\\s*<td>Tekniske sikkerhedsforanstaltninger</td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<label id=\"tiaOptOutToggle\" class=\"mb-2\">.*")));
	}

	@Test
	public void hiddenFieldIsNeitherAColumnNorAnExcelColumn() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("operationResponsibleUsers"));

		// the overview hands the grid column id to ColumnOptions as never shown
		mockMvc.perform(get("/assets"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("var hiddenColumnIds = [\"operationResponsible\"];")));

		// and the Excel dialog is not offered the DTO field
		mockMvc.perform(get("/rest/assets/export-metadata"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"fieldName\":\"description\"")))
				.andExpect(content().string(not(containsString("\"fieldName\":\"operationResponsibleUsers\""))));
	}

	@Test
	public void hiddenFieldIsNotSearchable() throws Exception {
		persistAsset();
		// the global search looks up the logged in user
		if (userDao.findById(TEST_USER_UUID).isEmpty()) {
			final User user = new User();
			user.setUuid(TEST_USER_UUID);
			user.setName("Testbruger");
			user.setActive(true);
			userDao.save(user);
		}

		// the global search finds the asset through its description while the field is shown
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of());
		mockMvc.perform(get("/rest/search/more").param("q", "Gemt beskrivelse").param("section", "ASSET").param("page", "0"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"name\":\"Synlighedsaktiv\"")));

		// and not once it is hidden, so the hit can't show the field's content
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("description"));
		mockMvc.perform(get("/rest/search/more").param("q", "Gemt beskrivelse").param("section", "ASSET").param("page", "0"))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/search-results").param("q", "Gemt beskrivelse"))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("Synlighedsaktiv"))));

		// the name is still searchable
		mockMvc.perform(get("/rest/search/more").param("q", "Synlighedsaktiv").param("section", "ASSET").param("page", "0"))
				.andExpect(status().isOk());
	}

	private Asset persistAsset() {
		// required by the view and not seeded in tests
		for (final String identifier : List.of("dp-supplier-accept-list", "dp-access-who-list", "dp-access-count-list",
				"dp-categories-list", "dp-person-categories-list", "dp-person-categories-sensitive-list",
				"dp-person-storage-duration-list", "dp-count-processing-list", "dp-receiver-list", "dpia-quality-checklist", "supervision-model")) {
			if (choiceService.findChoiceList(identifier).isEmpty()) {
				choiceService.save(ChoiceList.builder().identifier(identifier).name(identifier).multiSelect(false).customizable(false).build());
			}
		}
		// the renamable labels for the user fields, created per installation at startup
		settingsService.createSetting(KitosConstants.KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME, "Systemejer", "general", true);
		settingsService.createSetting(KitosConstants.KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME, "Systemansvarlig", "general", true);
		settingsService.createSetting(KitosConstants.KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME, "Driftsansvarlig", "general", true);

		final Asset asset = new Asset();
		asset.setName("Synlighedsaktiv");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setAiStatus(ContainsAITechnologyEnum.NO);
		asset.setArchive(ArchiveDuty.UNDECIDED);
		asset.setDescription("Gemt beskrivelse");
		// create() also adds the data processing and TIA the tabs render
		return assetService.create(asset);
	}
}
