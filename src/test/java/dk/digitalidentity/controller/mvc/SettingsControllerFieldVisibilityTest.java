package dk.digitalidentity.controller.mvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.FieldVisibilityService;

@Transactional
@AutoConfigureMockMvc
public class SettingsControllerFieldVisibilityTest extends BaseIntegrationTest {
	private static final String REFERER = "http://localhost/assets";

	@Autowired private MockMvc mockMvc;
	@Autowired private FieldVisibilityService fieldVisibilityService;

	@Test
	public void formRendersHiddenFieldUncheckedAndLockedFieldDisabled() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("archive"));

		mockMvc.perform(get("/settings/form").header("Referer", REFERER))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("name=\"fieldModule\" value=\"ASSET\"")))
				// hidden field: present but not checked
				.andExpect(content().string(matchesPattern("(?s).*<input type=\"checkbox\"[^>]*value=\"ASSET\\.archive\"(?![^>]*checked)[^>]*>.*")))
				// shown field: checked
				.andExpect(content().string(matchesPattern("(?s).*<input type=\"checkbox\"[^>]*value=\"ASSET\\.contractDate\"[^>]*checked[^>]*>.*")))
				// locked field: checked and disabled, with the reason
				// (attribute order is up to Thymeleaf, so checked and disabled are matched by lookahead)
				.andExpect(content().string(matchesPattern("(?s).*<input type=\"checkbox\"[^>]*value=\"ASSET\\.criticality\"(?=[^>]*checked)(?=[^>]*disabled)[^>]*>.*")))
				.andExpect(content().string(containsString("Løsningen beregner på feltet")));
	}

	@Test
	public void closedModuleIsStillInTheForm() throws Exception {
		// a closed module must be posted with its checkboxes, or saving would hide its fields
		mockMvc.perform(get("/settings/form").header("Referer", REFERER))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("name=\"fieldModule\" value=\"REGISTER\"")))
				.andExpect(content().string(containsString("value=\"REGISTER.purposeNotes\"")));
	}

	@Test
	public void uncheckedFieldsAreHiddenOnSave() throws Exception {
		final String[] allUnlockedButArchive = FieldModule.ASSET.fields().stream()
				.filter(f -> !f.isLocked() && !f.getKey().equals("archive"))
				.map(f -> "ASSET." + f.getKey())
				.toArray(String[]::new);

		mockMvc.perform(post("/settings/update").with(csrf().asHeader())
						.header("Referer", REFERER)
						.param("fieldModule", "ASSET")
						.param("shownField", allUnlockedButArchive))
				.andExpect(status().is3xxRedirection());

		assertThat(fieldVisibilityService.getHiddenKeys(FieldModule.ASSET)).containsExactly("archive");
	}

	@Test
	public void savingTheOtherSettingsWithoutTheFieldSectionLeavesVisibilityUntouched() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.ASSET, List.of("archive"));

		mockMvc.perform(post("/settings/update").with(csrf().asHeader()).header("Referer", REFERER))
				.andExpect(status().is3xxRedirection());

		assertThat(fieldVisibilityService.getHiddenKeys(FieldModule.ASSET)).containsExactly("archive");
	}

	@Test
	public void tamperedFormIsRejected() throws Exception {
		mockMvc.perform(post("/settings/update").with(csrf().asHeader())
						.header("Referer", REFERER)
						.param("fieldModule", "NOPE"))
				.andExpect(status().isBadRequest());
	}
}
