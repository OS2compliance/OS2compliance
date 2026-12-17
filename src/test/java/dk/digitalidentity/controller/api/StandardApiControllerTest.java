package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.StandardSectionDao;
import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.service.ApiClientService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Optional;

import static org.hamcrest.Matchers.containsInRelativeOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link StandardApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class StandardApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/standards";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000001";

	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
	private ApiClientService apiClientService;
	@Autowired
	private StandardTemplateDao standardTemplateDao;
	@Autowired
	private StandardTemplateSectionDao standardTemplateSectionDao;
	@Autowired
	private StandardSectionDao standardSectionDao;
	@Autowired
	private UserDao userDao;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
	}

	@Test
	public void canCreateAStandardThatTheOrganisationOwns() throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"test-own.1\", \"name\": \"API-test: egen standard\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").value("test-own.1"))
				.andExpect(jsonPath("$.name").value("API-test: egen standard"))
				.andExpect(jsonPath("$.supporting").value(true))
				.andExpect(jsonPath("$.sections").isEmpty());
		flushAndClear();

		mockMvc.perform(get(URL).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.identifier == 'test-own.1')].supporting").value(hasItem(true)));
	}

	@Test
	public void createRejectsInvalidStandards() throws Exception {
		createStandard("test-dublet");
		flushAndClear();

		assertCreateStatus("{ \"identifier\": \"test-dublet\", \"name\": \"Dublet\" }", 409);
		assertCreateStatus("{ \"name\": \"Uden identifier\" }", 400);
		assertCreateStatus("{ \"identifier\": \"test-uden-navn\" }", 400);
		assertCreateStatus("{ \"identifier\": \"med mellemrum\", \"name\": \"Ugyldig\" }", 400);
		assertCreateStatus("{ \"identifier\": \"med/skråstreg\", \"name\": \"Ugyldig\" }", 400);
	}

	@Test
	public void onlyStandardsTheOrganisationOwnsCanBeChanged() throws Exception {
		createStandard("test-update");
		saveBuiltInStandard("test-built-in");
		flushAndClear();

		mockMvc.perform(put(URL + "/{identifier}", "test-update")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Nyt navn\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-update").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Nyt navn"));

		mockMvc.perform(put(URL + "/{identifier}", "test-update")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/{identifier}", "test-built-in")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Må ikke ændres\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(delete(URL + "/{identifier}", "test-built-in").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(put(URL + "/{identifier}", "findes-ikke")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"name\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void anEmptyStandardCanBeDeletedButOneWithGroupsCannot() throws Exception {
		createStandard("test-empty");
		createStandard("test-full");
		flushAndClear();
		saveGroup("test-full", "1", "Gruppe");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}", "test-full").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isConflict());

		mockMvc.perform(delete(URL + "/{identifier}", "test-empty").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-empty").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void aStandardShowsItsSectionsInTheOrderOfTheStandard() throws Exception {
		saveBuiltInStandard("test-tree");
		final StandardTemplateSection group = saveGroup("test-tree", "1", "Gruppe 1");
		saveSection(group, "test-tree_1.2", "1.2", "Andet krav", 2);
		saveSection(group, "test-tree_1.1", "1.1", "Første krav", 1);
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-tree").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.supporting").value(false))
				.andExpect(jsonPath("$.sections[*].identifier", containsInRelativeOrder("test-tree_1", "test-tree_1.1", "test-tree_1.2")))
				.andExpect(jsonPath("$.sections[0].number").value("1"))
				.andExpect(jsonPath("$.sections[0].text").value("Gruppe 1"))
				.andExpect(jsonPath("$.sections[0].parentIdentifier").doesNotExist())
				.andExpect(jsonPath("$.sections[0].status").doesNotExist())
				.andExpect(jsonPath("$.sections[1].parentIdentifier").value("test-tree_1"))
				.andExpect(jsonPath("$.sections[1].number").value("1.1"))
				.andExpect(jsonPath("$.sections[1].status").value("NOT_STARTED"))
				.andExpect(jsonPath("$.sections[1].selected").value(true))
				.andExpect(jsonPath("$.sections[1].name").value("1.1 Første krav"));
	}

	@Test
	public void aSectionCanBeUpdatedAlsoInAStandardThatComesWithOS2compliance() throws Exception {
		saveBuiltInStandard("test-section");
		final StandardTemplateSection group = saveGroup("test-section", "1", "Gruppe");
		saveSection(group, "test-section_1.1", "1.1", "Krav", 1);
		flushAndClear();
		final int version = readVersion("test-section", "test-section_1.1");

		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", "test-section", "test-section_1.1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                    {
                        "version": %d, "status": "READY", "selected": false,
                        "responsibleUser": { "uuid": "%s" },
                        "reason": "Gælder ikke os", "description": "Beskrivelse af opfyldelse",
                        "nsisPractice": "Praksis", "nsisSmart": "Smart",
                        "properties": [ { "key": "mysystem_id", "value": "1234ABC" } ]
                    }
                    """.formatted(version, USER_UUID)))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", "test-section", "test-section_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("READY"))
				.andExpect(jsonPath("$.selected").value(false))
				.andExpect(jsonPath("$.responsibleUser.uuid").value(USER_UUID))
				.andExpect(jsonPath("$.reason").value("Gælder ikke os"))
				.andExpect(jsonPath("$.description").value("Beskrivelse af opfyldelse"))
				.andExpect(jsonPath("$.nsisPractice").value("Praksis"))
				.andExpect(jsonPath("$.nsisSmart").value("Smart"))
				.andExpect(jsonPath("$.properties[0].key").value("mysystem_id"))
				.andExpect(jsonPath("$.text").value("Krav"));
	}

	@Test
	public void leftOutFieldsAreClearedButStatusAndSelectionAreRequired() throws Exception {
		saveBuiltInStandard("test-clear");
		final StandardTemplateSection group = saveGroup("test-clear", "1", "Gruppe");
		saveSection(group, "test-clear_1.1", "1.1", "Krav", 1);
		flushAndClear();
		final int firstVersion = readVersion("test-clear", "test-clear_1.1");

		updateSection("test-clear", "test-clear_1.1", """
            { "version": %d, "status": "IN_PROGRESS", "selected": true, "responsibleUser": { "uuid": "%s" }, "reason": "Begrundelse" }
            """.formatted(firstVersion, USER_UUID), 204);
		flushAndClear();
		final int secondVersion = readVersion("test-clear", "test-clear_1.1");
		updateSection("test-clear", "test-clear_1.1", """
            { "version": %d, "status": "IN_PROGRESS", "selected": true }
            """.formatted(secondVersion), 204);
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", "test-clear", "test-clear_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.responsibleUser").doesNotExist())
				.andExpect(jsonPath("$.reason").doesNotExist());

		final int thirdVersion = readVersion("test-clear", "test-clear_1.1");
		updateSection("test-clear", "test-clear_1.1", "{ \"version\": %d, \"selected\": true }".formatted(thirdVersion), 400);
		updateSection("test-clear", "test-clear_1.1", "{ \"version\": %d, \"status\": \"READY\" }".formatted(thirdVersion), 400);
		updateSection("test-clear", "test-clear_1.1", "{ \"status\": \"READY\", \"selected\": true }", 400);
		updateSection("test-clear", "test-clear_1.1", "{ \"version\": %d, \"status\": \"FOO\", \"selected\": true }".formatted(thirdVersion), 400);
		updateSection("test-clear", "test-clear_1.1",
				"{ \"version\": %d, \"status\": \"READY\", \"selected\": true, \"responsibleUser\": { \"uuid\": \"unknown\" } }".formatted(thirdVersion), 400);
	}

	@Test
	public void updateWithOldVersionConflicts() throws Exception {
		saveBuiltInStandard("test-conflict");
		final StandardTemplateSection group = saveGroup("test-conflict", "1", "Gruppe");
		saveSection(group, "test-conflict_1.1", "1.1", "Krav", 1);
		flushAndClear();

		updateSection("test-conflict", "test-conflict_1.1", "{ \"version\": 999, \"status\": \"READY\", \"selected\": true }", 409);
	}

	@Test
	public void aHeadingAndUnknownSectionsCannotBeUpdated() throws Exception {
		createStandard("test-own-sections");
		saveBuiltInStandard("test-other");
		flushAndClear();
		final StandardTemplateSection heading = saveGroup("test-own-sections", "1", "Overskrift");
		final StandardTemplateSection otherGroup = saveGroup("test-other", "1", "Anden gruppe");
		saveSection(otherGroup, "test-other_1.1", "1.1", "Krav", 1);
		flushAndClear();

		updateSection("test-own-sections", heading.getIdentifier(), "{ \"version\": 0, \"status\": \"READY\", \"selected\": true }", 400);
		updateSection("test-own-sections", "findes-ikke", "{ \"version\": 0, \"status\": \"READY\", \"selected\": true }", 404);
		// The section belongs to another standard
		updateSection("test-own-sections", "test-other_1.1", "{ \"version\": 0, \"status\": \"READY\", \"selected\": true }", 404);
		updateSection("findes-ikke", "test-other_1.1", "{ \"version\": 0, \"status\": \"READY\", \"selected\": true }", 404);
		mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", "test-own-sections", "test-other_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void unknownStandardGivesNotFound() throws Exception {
		mockMvc.perform(get(URL + "/{identifier}", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
		mockMvc.perform(delete(URL + "/{identifier}", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	private void createStandard(final String identifier) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"" + identifier + "\", \"name\": \"Standard " + identifier + "\" }"))
				.andExpect(status().isCreated());
	}

	private void saveBuiltInStandard(final String identifier) {
		standardTemplateDao.save(StandardTemplate.builder()
				.identifier(identifier).name("Indbygget " + identifier).supporting(false).standardTemplateSections(new ArrayList<>()).build());
	}

	// A group is a section without a parent, and it belongs to the standard
	private StandardTemplateSection saveGroup(final String standardIdentifier, final String number, final String text) {
		final StandardTemplate template = standardTemplateDao.findByIdentifier(standardIdentifier);
		return standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier(standardIdentifier + "_" + number).section(number).description(text).sortKey(Integer.parseInt(number))
				.standardTemplate(template).build());
	}

	// A section has a parent and its own StandardSection that holds the status
	private void saveSection(final StandardTemplateSection parent, final String identifier, final String number, final String text, final int sortKey) {
		final StandardTemplateSection templateSection = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier(identifier).section(number).description(text).sortKey(sortKey).parent(parent).build());
		final StandardSection section = new StandardSection();
		section.setTemplateSection(templateSection);
		section.setName(number + " " + text);
		section.setStatus(StandardSectionStatus.NOT_STARTED);
		section.setSelected(true);
		standardSectionDao.save(section);
	}

	private int readVersion(final String standard, final String section) throws Exception {
		final String response = mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", standard, section).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.version");
	}

	private void updateSection(final String standard, final String section, final String body, final int expected) throws Exception {
		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", standard, section)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void assertCreateStatus(final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
