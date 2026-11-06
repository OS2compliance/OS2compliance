package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.NotifyService;
import dk.digitalidentity.service.TaskService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link TaskApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class TaskApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/tasks";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@MockitoBean
	private NotifyService notifyService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private TagDao tagDao;
	@Autowired
	private TaskService taskService;
	@Autowired
	private EntityManager entityManager;

	private User user;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		user = userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
	}

	@Test
	public void canCreateCheckWithAllFields() throws Exception {
		final Tag tag = tagDao.save(Tag.builder().value("GDPR").build());
		final LocalDate deadline = LocalDate.now().plusDays(30);

		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "name": "Gennemgå adgangsrettigheder",
                        "taskType": "CHECK",
                        "description": "Beskrivelse",
                        "responsibleUsers": [ { "uuid": "%s" } ],
                        "nextDeadline": "%s",
                        "repetition": "YEARLY",
                        "notificationReminders": [ "SEVENDAYSBEFORE" ],
                        "includeInReport": true,
                        "links": [ { "url": "confluence/procedure", "name": "Procedure" } ],
                        "subTasks": [ { "name": "Trin 1", "completed": true } ],
                        "tags": [ { "id": %d } ],
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """.formatted(USER_UUID, deadline, tag.getId())))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.taskType").value("CHECK"))
				.andExpect(jsonPath("$.status").value("FUTURE"))
				.andExpect(jsonPath("$.repetition").value("YEARLY"))
				.andExpect(jsonPath("$.startDate").value(LocalDate.now().toString()))
				.andExpect(jsonPath("$.notifyResponsible").value(true))
				.andExpect(jsonPath("$.includeInReport").value(true))
				.andExpect(jsonPath("$.responsibleUsers[0].uuid").value(USER_UUID))
				.andExpect(jsonPath("$.notificationReminders[0]").value("SEVENDAYSBEFORE"))
				.andExpect(jsonPath("$.links[0].url").value("https://confluence/procedure"))
				.andExpect(jsonPath("$.links[0].name").value("Procedure"))
				.andExpect(jsonPath("$.subTasks[0].completed").value(true))
				.andExpect(jsonPath("$.tags[0].value").value("GDPR"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"));
	}

	@Test
	public void createNotifiesResponsibleAndIgnoresRepetitionOnTasks() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(taskJson("TASK", null, LocalDate.now().plusDays(10), "\"repetition\": \"YEARLY\",")))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.repetition").doesNotExist());

		verify(notifyService).notifyTaskResponsible(any(Task.class));
	}

	@Test
	public void createRequiresResponsibleUser() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "Opgave", "taskType": "TASK", "responsibleUsers": [], "nextDeadline": "%s" }
                    """.formatted(LocalDate.now().plusDays(10))))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void createRejectsStartDateAfterDeadline() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(taskJson("TASK", LocalDate.now().plusDays(20), LocalDate.now().plusDays(10), "")))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void createRejectsUnknownUser() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    { "name": "Opgave", "taskType": "TASK", "responsibleUsers": [ { "uuid": "unknown" } ], "nextDeadline": "%s" }
                    """.formatted(LocalDate.now().plusDays(10))))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void listCanBeFilteredOnType() throws Exception {
		createTask(TaskType.TASK, "Opgave");
		createTask(TaskType.CHECK, "Kontrol");
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy").queryParam("type", "CHECK"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.name == 'Kontrol')]").isNotEmpty())
				.andExpect(jsonPath("$.content[?(@.taskType == 'TASK')]").isEmpty());
	}

	@Test
	public void readUnknownTaskGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{id}", 999999999L).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void updateReplacesLinksAndSubTasks() throws Exception {
		final Task task = createTask(TaskType.TASK, "Opgave");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", task.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "version": %d,
                        "name": "Nyt navn",
                        "taskType": "TASK",
                        "responsibleUsers": [ { "uuid": "%s" } ],
                        "nextDeadline": "%s",
                        "links": [ { "url": "https://nyt.dk" } ],
                        "subTasks": [ { "name": "Delopgave" } ]
                    }
                    """.formatted(task.getVersion(), USER_UUID, LocalDate.now().plusDays(40))))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", task.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"))
				.andExpect(jsonPath("$.links.length()").value(1))
				.andExpect(jsonPath("$.links[0].url").value("https://nyt.dk"))
				.andExpect(jsonPath("$.subTasks[0].name").value("Delopgave"));
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		final Task task = createTask(TaskType.TASK, "Opgave");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", task.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson(task.getVersion() + 1, "TASK")))
				.andDo(print()).andExpect(status().isConflict());
	}

	@Test
	public void updateCannotChangeTaskType() throws Exception {
		final Task task = createTask(TaskType.TASK, "Opgave");
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", task.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson(task.getVersion(), "CHECK")))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void updateKeepsPropertiesManagedByOs2compliance() throws Exception {
		final Task task = new Task();
		task.setName("Kontrol");
		task.setTaskType(TaskType.CHECK);
		task.setNextDeadline(LocalDate.now().plusDays(30));
		task.setResponsibleUsers(new HashSet<>(Set.of(user)));
		task.getProperties().add(Property.builder().key("linked_threat").value("999999").entity(task).build());
		final Task saved = taskService.saveTask(task);
		flushAndClear();

		mockMvc.perform(put(URL + "/{id}", saved.getId())
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "version": %d,
                        "name": "Kontrol",
                        "taskType": "CHECK",
                        "responsibleUsers": [ { "uuid": "%s" } ],
                        "nextDeadline": "%s",
                        "properties": [
                            { "key": "mysystem_id", "value": "1234ABC" },
                            { "key": "linked_threat", "value": "1" }
                        ]
                    }
                    """.formatted(saved.getVersion(), USER_UUID, LocalDate.now().plusDays(30))))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", saved.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.properties[?(@.key == 'linked_threat')].value").value(hasItem("999999")))
				.andExpect(jsonPath("$.properties[?(@.key == 'mysystem_id')].value").value(hasItem("1234ABC")));
	}

	@Test
	public void deleteRemovesTask() throws Exception {
		final Task task = createTask(TaskType.TASK, "Opgave");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{id}", task.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());

		flushAndClear();
		mockMvc.perform(get(URL + "/{id}", task.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private Task createTask(final TaskType taskType, final String name) {
		final Task task = new Task();
		task.setName(name);
		task.setTaskType(taskType);
		task.setNextDeadline(LocalDate.now().plusDays(30));
		task.setResponsibleUsers(new HashSet<>(Set.of(user)));
		return taskService.saveTask(task);
	}

	private String taskJson(final String taskType, final LocalDate startDate, final LocalDate deadline, final String extra) {
		final String start = startDate == null ? "" : "\"startDate\": \"%s\",".formatted(startDate);
		return """
            {
                "name": "Opgave",
                "taskType": "%s",
                "responsibleUsers": [ { "uuid": "%s" } ],
                %s
                %s
                "nextDeadline": "%s"
            }
            """.formatted(taskType, USER_UUID, start, extra, deadline);
	}

	private String updateJson(final int version, final String taskType) {
		return """
            {
                "version": %d,
                "name": "Opgave",
                "taskType": "%s",
                "responsibleUsers": [ { "uuid": "%s" } ],
                "nextDeadline": "%s"
            }
            """.formatted(version, taskType, USER_UUID, LocalDate.now().plusDays(30));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
