package dk.digitalidentity.controller.rest;

import dk.digitalidentity.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
public class DeveloperRestControllerTest extends BaseIntegrationTest {
	private static final String BASE_URL = "/rest/admin/developer/datamodel";

	@Autowired
	private MockMvc mockMvc;

	@Test
	public void listsBusinessTablesOnly() throws Exception {
		mockMvc.perform(get(BASE_URL + "/entities"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasItem("tasks")))
				.andExpect(jsonPath("$", not(hasItem("view_gridjs_tasks"))));
	}

	@Test
	public void returnsDiagramForEntity() throws Exception {
		mockMvc.perform(get(BASE_URL + "/er-diagram").queryParam("entity", "tasks").queryParam("depth", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(startsWith("erDiagram")))
				.andExpect(content().string(containsString("tasks {")));
	}

	@Test
	public void unknownEntityGivesNotFound() throws Exception {
		mockMvc.perform(get(BASE_URL + "/er-diagram").queryParam("entity", "does-not-exist"))
				.andExpect(status().isNotFound());
	}

	@Test
	public void downloadSetsAttachmentHeader() throws Exception {
		mockMvc.perform(get(BASE_URL + "/er-diagram").queryParam("download", "true"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString("os2compliance-er-diagram.mmd")));
	}
}
