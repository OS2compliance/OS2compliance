package dk.digitalidentity.controller.mvc;

import static dk.digitalidentity.Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.FieldVisibilityService;
import dk.digitalidentity.service.RegisterService;

/**
 * Hidden register fields are rendered with d-none, not left out: the update endpoints set a field that is
 * not posted to null.
 */
@Transactional
@AutoConfigureMockMvc
public class RegisterViewFieldVisibilityTest extends BaseIntegrationTest {
	@Autowired private MockMvc mockMvc;
	@Autowired private RegisterService registerService;
	@Autowired private ChoiceService choiceService;
	@Autowired private FieldVisibilityService fieldVisibilityService;

	@Test
	public void hiddenFieldsAreRenderedHiddenWithTheirValue() throws Exception {
		final Register register = persistRegister();
		fieldVisibilityService.setHiddenKeys(FieldModule.REGISTER, List.of("securityPrecautions", "purposeNotes", "accessWhoIdentifiers"));

		mockMvc.perform(get("/registers/{id}", register.getId()))
				.andExpect(status().isOk())
				// Generelt
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"form-group row d-none\">\\s*<label for=\"securityPrecautions\".*?value=\"Gemte foranstaltninger\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"form-group row\">\\s*<label for=\"informationResponsible\".*")))
				// Formål & Lovhjemmel
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-4 d-none\">\\s*<label for=\"purposeNotes\".*")))
				// Databehandling: the shared fragment uses the register's own settings for the register's data processing
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"d-none\">\\s*<td>Hvem har adgang til personoplysningerne</td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr>\\s*<td>Hvor mange har adgang til personoplysningerne</td>.*")));
	}

	@Test
	public void assetSettingsDoNotHideTheRegistersDataProcessing() throws Exception {
		final Register register = persistRegister();
		fieldVisibilityService.setHiddenKeys(FieldModule.REGISTER, List.of());
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("accessWhoIdentifiers"));

		mockMvc.perform(get("/registers/{id}", register.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<tr>\\s*<td>Hvem har adgang til personoplysningerne</td>.*")));
	}

	@Test
	public void editDialogHidesHiddenFields() throws Exception {
		final Register register = persistRegister();
		fieldVisibilityService.setHiddenKeys(FieldModule.REGISTER, List.of("responsibleOus"));

		mockMvc.perform(get("/registers/form").param("id", register.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"form-group row mt-3 d-none\">\\s*<label for=\"\\w+OuSelect\".*")))
				// the title is untouched
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"form-group row mt-3\">\\s*<label class=\"col-sm-3 col-form-label\">Titel</label>.*")));
	}

	@Test
	public void hiddenFieldIsNeitherAColumnNorAnExcelColumn() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.REGISTER, List.of("responsibleOus"));

		mockMvc.perform(get("/registers"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("var hiddenColumnIds = [\"afdeling\"];")));

		mockMvc.perform(get("/rest/registers/export-metadata"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"fieldName\":\"name\"")))
				.andExpect(content().string(not(containsString("\"fieldName\":\"responsibleOUs\""))));
	}

	private Register persistRegister() {
		// required by the view and not seeded in tests
		for (final String identifier : List.of("dp-access-who-list", "dp-access-count-list", "dp-categories-list",
				"dp-person-categories-list", "dp-person-categories-sensitive-list", "dp-person-storage-duration-list",
				"dp-count-processing-list", "dp-receiver-list", "register-gdpr", "register-gdpr-p6", "register-gdpr-p7",
				"organisation-assessment-columns")) {
			if (choiceService.findChoiceList(identifier).isEmpty()) {
				choiceService.save(ChoiceList.builder().identifier(identifier).name(identifier).multiSelect(false).customizable(false).build());
			}
		}

		final Register register = new Register();
		register.setName("Synlighedsfortegnelse");
		register.setStatus(choiceService.getValue(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		register.setSecurityPrecautions("Gemte foranstaltninger");
		return registerService.save(register);
	}
}
