package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.TaskDao;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.RelationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class SupplierControllerViewTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@Autowired private SupplierDao supplierDao;
	@Autowired private TaskDao taskDao;
	@Autowired private ChoiceService choiceService;
	@Autowired private RelationService relationService;

	@Test
	public void rendersLinkToRelatedTask() throws Exception {
		// required by the view and not seeded in tests
		choiceService.save(ChoiceList.builder().identifier("dp-supplier-accept-list").name("Accept").multiSelect(false).customizable(false).build());
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");
		supplierDao.save(supplier);
		final Task task = new Task();
		task.setName("Opgave");
		task.setNextDeadline(LocalDate.of(2099, 1, 1));
		taskDao.save(task);
		relationService.addRelation(supplier, task);

		mockMvc.perform(get("/suppliers/{id}", supplier.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("href=\"/tasks/" + task.getId() + "\"")));
	}
}
