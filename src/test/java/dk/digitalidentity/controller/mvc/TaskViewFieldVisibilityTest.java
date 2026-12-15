package dk.digitalidentity.controller.mvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.TaskDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.FieldVisibilityService;

/**
 * Hidden task fields are rendered with d-none, not left out: the edit endpoint sets a field that is not posted to null.
 */
@Transactional
@AutoConfigureMockMvc
public class TaskViewFieldVisibilityTest extends BaseIntegrationTest {
	@Autowired private MockMvc mockMvc;
	@Autowired private TaskDao taskDao;
	@Autowired private UserDao userDao;
	@Autowired private FieldVisibilityService fieldVisibilityService;
	@Autowired private ChoiceService choiceService;

	@Test
	public void hiddenFieldsAreRenderedHiddenWithTheirValue() throws Exception {
		final Task task = persistTask();
		fieldVisibilityService.setHiddenKeys(FieldModule.TASK, List.of("description", "completionDocumentationLink"));

		mockMvc.perform(get("/tasks/{id}", task.getId()))
				.andExpect(status().isOk())
				// the task
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3 d-none\">\\s*<label for=\"description\".*?>Gemt beskrivelse</textarea>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3\">\\s*<label for=\"taskDescriptionTemplateSelect\".*")))
				// the completion dialog
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"completionLinkForDocument\".*")))
				// a locked field is untouched
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3\">\\s*<label for=\"deadline\".*")));
	}

	@Test
	public void editDialogHidesHiddenFieldsWithTheirValue() throws Exception {
		final Task task = persistTask();
		fieldVisibilityService.setHiddenKeys(FieldModule.TASK, List.of("description", "department"));

		mockMvc.perform(get("/tasks/form").param("id", task.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"description\".*?>Gemt beskrivelse</textarea>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"taskEditFormTaskDepartmentSelect\".*")))
				// shown and locked fields are untouched
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3\">\\s*<label for=\"taskEditFormTaskOuSelect\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3\">\\s*<label for=\"taskEditFormTaskDeadline\".*")));
	}

	@Test
	public void hiddenFieldIsNeitherAColumnNorAnExcelColumn() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.TASK, List.of("responsibleOu"));

		mockMvc.perform(get("/tasks"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("var hiddenColumnIds = [\"afdeling\"];")));

		mockMvc.perform(get("/rest/tasks/export-metadata"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"fieldName\":\"name\"")))
				.andExpect(content().string(not(containsString("\"fieldName\":\"responsibleOU\""))));
	}

	private Task persistTask() {
		// required by the view and not seeded in tests
		if (choiceService.findChoiceList("task-description-template").isEmpty()) {
			choiceService.save(ChoiceList.builder().identifier("task-description-template").name("task-description-template").multiSelect(false).customizable(false).build());
		}

		final User owner = new User();
		owner.setName("Ansvarlig");
		owner.setActive(true);
		userDao.save(owner);

		final Task task = new Task();
		task.setName("Synlighedsopgave");
		task.setStartDate(LocalDate.of(2099, 1, 1));
		task.setNextDeadline(LocalDate.of(2099, 2, 1));
		task.setDescription("Gemt beskrivelse");
		task.setResponsibleUsers(new HashSet<>(Set.of(owner)));
		return taskDao.save(task);
	}
}
