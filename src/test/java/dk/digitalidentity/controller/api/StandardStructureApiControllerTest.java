package dk.digitalidentity.controller.api;

import com.jayway.jsonpath.JsonPath;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ContactDao;
import dk.digitalidentity.dao.StandardSectionDao;
import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Contact;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.RelationService;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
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
 * Integration tests for {@link StandardStructureApiController}
 */
@Transactional
@AutoConfigureMockMvc
public class StandardStructureApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/standards";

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
	private ContactDao contactDao;
	@Autowired
	private RelationService relationService;
	@Autowired
	private EntityManager entityManager;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void canCreateGroupsAndSectionsThatAreNumberedLikeInTheUserInterface() throws Exception {
		createStandard("test-structure");
		mockMvc.perform(post(URL + "/{identifier}/groups", "test-structure")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"1\", \"text\": \"Første gruppe\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").value("test-structure_1"))
				.andExpect(jsonPath("$.number").value("1"))
				.andExpect(jsonPath("$.text").value("Første gruppe"))
				.andExpect(jsonPath("$.sortKey").value(1))
				.andExpect(jsonPath("$.status").doesNotExist());

		mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections", "test-structure", "test-structure_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"text\": \"Første krav\" }"))
				.andDo(print()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.identifier").value("test-structure_1.1"))
				.andExpect(jsonPath("$.parentIdentifier").value("test-structure_1"))
				.andExpect(jsonPath("$.number").value("1.1"))
				.andExpect(jsonPath("$.text").value("Første krav"))
				.andExpect(jsonPath("$.name").value("1.1 Første krav"))
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.selected").value(true));
		createSection("test-structure", "test-structure_1", "Andet krav");
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-structure").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.sections[*].identifier", containsInRelativeOrder("test-structure_1", "test-structure_1.1", "test-structure_1.2")))
				.andExpect(jsonPath("$.sections[2].number").value("1.2"));
	}

	@Test
	public void groupNumbersHaveToBeValidAndUnique() throws Exception {
		createStandard("test-numbers");
		createGroup("test-numbers", "1", "Gruppe");
		flushAndClear();

		assertGroupStatus("test-numbers", "{ \"number\": \"1\", \"text\": \"Dublet\" }", 409);
		assertGroupStatus("test-numbers", "{ \"number\": \"A\", \"text\": \"Ugyldigt\" }", 400);
		assertGroupStatus("test-numbers", "{ \"number\": \"1..2\", \"text\": \"Ugyldigt\" }", 400);
		assertGroupStatus("test-numbers", "{ \"number\": \"1234567890\", \"text\": \"For langt\" }", 400);
		assertGroupStatus("test-numbers", "{ \"text\": \"Uden nummer\" }", 400);
		assertGroupStatus("test-numbers", "{ \"number\": \"2\" }", 400);
		assertGroupStatus("findes-ikke", "{ \"number\": \"2\", \"text\": \"Ukendt standard\" }", 404);
	}

	@Test
	public void theStructureOfAStandardThatComesWithOS2complianceCannotBeChanged() throws Exception {
		standardTemplateDao.save(StandardTemplate.builder()
				.identifier("test-built-in").name("Indbygget").supporting(false).standardTemplateSections(new ArrayList<>()).build());
		final StandardTemplateSection group = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("test-built-in_1").section("1").description("Gruppe").sortKey(1)
				.standardTemplate(standardTemplateDao.findByIdentifier("test-built-in")).build());
		final StandardTemplateSection section = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("test-built-in_1.1").section("1.1").description("Krav").sortKey(11).parent(group).build());
		final StandardSection instance = new StandardSection();
		instance.setTemplateSection(section);
		instance.setName("1.1 Krav");
		instance.setStatus(StandardSectionStatus.NOT_STARTED);
		standardSectionDao.save(instance);
		flushAndClear();

		assertGroupStatus("test-built-in", "{ \"number\": \"2\", \"text\": \"Ny\" }", 400);
		mockMvc.perform(put(URL + "/{identifier}/groups/{groupIdentifier}", "test-built-in", "test-built-in_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"1\", \"text\": \"Ændret\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(delete(URL + "/{identifier}/groups/{groupIdentifier}", "test-built-in", "test-built-in_1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections", "test-built-in", "test-built-in_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"text\": \"Nyt krav\" }"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(delete(URL + "/{identifier}/sections/{sectionIdentifier}", "test-built-in", "test-built-in_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isBadRequest());
		mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections/reorder", "test-built-in", "test-built-in_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("[ \"test-built-in_1.1\" ]"))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void aNewNumberOfAGroupRenumbersItsSections() throws Exception {
		createStandard("test-renumber");
		createGroup("test-renumber", "1", "Gruppe");
		createGroup("test-renumber", "2", "Anden gruppe");
		createSection("test-renumber", "test-renumber_1", "Krav A");
		createSection("test-renumber", "test-renumber_1", "Krav B");
		flushAndClear();

		mockMvc.perform(put(URL + "/{identifier}/groups/{groupIdentifier}", "test-renumber", "test-renumber_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"5\", \"text\": \"Ny tekst\" }"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-renumber").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-renumber_1')].number").value(org.hamcrest.Matchers.hasItem("5")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-renumber_1')].text").value(org.hamcrest.Matchers.hasItem("Ny tekst")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-renumber_1.1')].number").value(org.hamcrest.Matchers.hasItem("5.1")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-renumber_1.1')].name").value(org.hamcrest.Matchers.hasItem("5.1 Krav A")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-renumber_1.2')].name").value(org.hamcrest.Matchers.hasItem("5.2 Krav B")));

		mockMvc.perform(put(URL + "/{identifier}/groups/{groupIdentifier}", "test-renumber", "test-renumber_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"2\", \"text\": \"Nummeret er taget\" }"))
				.andDo(print()).andExpect(status().isConflict());
		mockMvc.perform(put(URL + "/{identifier}/groups/{groupIdentifier}", "test-renumber", "findes-ikke")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"9\", \"text\": \"Ukendt\" }"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void theTextOfASectionCanBeChangedOnlyInAStandardTheOrganisationOwns() throws Exception {
		createStandard("test-text");
		createGroup("test-text", "1", "Gruppe");
		createSection("test-text", "test-text_1", "Gammel tekst");
		flushAndClear();
		final int version = readVersion("test-text", "test-text_1.1");

		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", "test-text", "test-text_1.1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"status\": \"IN_PROGRESS\", \"selected\": true, \"text\": \"Ny tekst\" }".formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", "test-text", "test-text_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.text").value("Ny tekst"))
				.andExpect(jsonPath("$.name").value("1.1 Ny tekst"));

		final int nextVersion = readVersion("test-text", "test-text_1.1");
		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", "test-text", "test-text_1.1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"status\": \"IN_PROGRESS\", \"selected\": true, \"text\": \" \" }".formatted(nextVersion)))
				.andDo(print()).andExpect(status().isBadRequest());
	}

	@Test
	public void aSectionOfAStandardThatComesWithOS2complianceKeepsItsText() throws Exception {
		standardTemplateDao.save(StandardTemplate.builder()
				.identifier("test-fixed-text").name("Indbygget").supporting(false).standardTemplateSections(new ArrayList<>()).build());
		final StandardTemplateSection group = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("test-fixed-text_1").section("1").description("Gruppe").sortKey(1)
				.standardTemplate(standardTemplateDao.findByIdentifier("test-fixed-text")).build());
		final StandardTemplateSection section = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("test-fixed-text_1.1").section("1.1").description("Krav").sortKey(11).parent(group).build());
		final StandardSection instance = new StandardSection();
		instance.setTemplateSection(section);
		instance.setName("1.1 Krav");
		instance.setStatus(StandardSectionStatus.NOT_STARTED);
		standardSectionDao.save(instance);
		flushAndClear();
		final int version = readVersion("test-fixed-text", "test-fixed-text_1.1");

		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", "test-fixed-text", "test-fixed-text_1.1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"status\": \"READY\", \"selected\": true, \"text\": \"Ændret tekst\" }".formatted(version)))
				.andDo(print()).andExpect(status().isBadRequest());
		// The same text can be sent back unchanged, like when a read is sent back as an update
		mockMvc.perform(put(URL + "/{identifier}/sections/{sectionIdentifier}", "test-fixed-text", "test-fixed-text_1.1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"version\": %d, \"status\": \"READY\", \"selected\": true, \"text\": \"Krav\" }".formatted(version)))
				.andDo(print()).andExpect(status().isNoContent());
	}

	@Test
	public void deletingASectionRenumbersTheOthersAndRemovesItsRelations() throws Exception {
		createStandard("test-delete");
		createGroup("test-delete", "1", "Gruppe");
		createSection("test-delete", "test-delete_1", "Første");
		createSection("test-delete", "test-delete_1", "Anden");
		createSection("test-delete", "test-delete_1", "Tredje");
		final Contact contact = new Contact();
		contact.setName("En kontakt");
		contactDao.save(contact);
		flushAndClear();
		final StandardSection second = standardSectionDao.findByTemplateSectionIdentifier("test-delete_1.2").orElseThrow();
		relationService.addRelation(second, entityManager.find(Contact.class, contact.getId()));
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/sections/{sectionIdentifier}", "test-delete", "test-delete_1.2").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-delete").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.sections[*].identifier", containsInRelativeOrder("test-delete_1", "test-delete_1.1", "test-delete_1.3")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-delete_1.3')].number").value(org.hamcrest.Matchers.hasItem("1.2")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-delete_1.3')].name").value(org.hamcrest.Matchers.hasItem("1.2 Tredje")));
		assertTrue(relationService.findRelatedToWithType(entityManager.find(Contact.class, contact.getId()), RelationType.STANDARD_SECTION).isEmpty());

		mockMvc.perform(delete(URL + "/{identifier}/sections/{sectionIdentifier}", "test-delete", "findes-ikke").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNotFound());
	}

	@Test
	public void aGroupCanOnlyBeDeletedWhenItIsEmpty() throws Exception {
		createStandard("test-group-delete");
		createGroup("test-group-delete", "1", "Gruppe");
		createSection("test-group-delete", "test-group-delete_1", "Krav");
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/groups/{groupIdentifier}", "test-group-delete", "test-group-delete_1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isConflict());
		mockMvc.perform(delete(URL + "/{identifier}/sections/{sectionIdentifier}", "test-group-delete", "test-group-delete_1.1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(delete(URL + "/{identifier}/groups/{groupIdentifier}", "test-group-delete", "test-group-delete_1").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();
		mockMvc.perform(get(URL + "/{identifier}", "test-group-delete").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.sections").isEmpty());
	}

	@Test
	public void sectionsCanBeReorderedAndAreNumberedInTheNewOrder() throws Exception {
		createStandard("test-reorder");
		createGroup("test-reorder", "1", "Gruppe");
		createGroup("test-reorder", "2", "Anden gruppe");
		createSection("test-reorder", "test-reorder_1", "A");
		createSection("test-reorder", "test-reorder_1", "B");
		createSection("test-reorder", "test-reorder_1", "C");
		final String otherSection = createSection("test-reorder", "test-reorder_2", "Andet");
		flushAndClear();

		mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections/reorder", "test-reorder", "test-reorder_1")
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("[ \"test-reorder_1.3\", \"test-reorder_1.1\", \"test-reorder_1.2\" ]"))
				.andDo(print()).andExpect(status().isNoContent());
		flushAndClear();

		mockMvc.perform(get(URL + "/{identifier}", "test-reorder").header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.sections[*].text", containsInRelativeOrder("Gruppe", "C", "A", "B", "Anden gruppe", "Andet")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-reorder_1.3')].number").value(org.hamcrest.Matchers.hasItem("1.1")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-reorder_1.3')].name").value(org.hamcrest.Matchers.hasItem("1.1 C")))
				.andExpect(jsonPath("$.sections[?(@.identifier == 'test-reorder_1.2')].name").value(org.hamcrest.Matchers.hasItem("1.3 B")));

		assertReorderStatus("test-reorder", "test-reorder_1", "[ \"test-reorder_1.3\", \"test-reorder_1.1\" ]", 400);
		assertReorderStatus("test-reorder", "test-reorder_1", "[ \"test-reorder_1.3\", \"test-reorder_1.1\", \"test-reorder_1.1\" ]", 400);
		assertReorderStatus("test-reorder", "test-reorder_1", "[ \"test-reorder_1.3\", \"test-reorder_1.1\", \"" + otherSection + "\" ]", 400);
		assertReorderStatus("test-reorder", "test-reorder_1", "[ \"test-reorder_1.3\", \"test-reorder_1.1\", \"findes-ikke\" ]", 400);
		assertReorderStatus("test-reorder", "test-reorder_1", "[ ]", 400);
		assertReorderStatus("test-reorder", "findes-ikke", "[ \"test-reorder_1.1\" ]", 404);
	}

	private void createStandard(final String identifier) throws Exception {
		mockMvc.perform(post(URL)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"identifier\": \"" + identifier + "\", \"name\": \"Standard " + identifier + "\" }"))
				.andExpect(status().isCreated());
	}

	private void createGroup(final String standard, final String number, final String text) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/groups", standard)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"number\": \"%s\", \"text\": \"%s\" }".formatted(number, text)))
				.andExpect(status().isCreated());
	}

	private String createSection(final String standard, final String group, final String text) throws Exception {
		final String response = mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections", standard, group)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ \"text\": \"" + text + "\" }"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.identifier");
	}

	private int readVersion(final String standard, final String section) throws Exception {
		final String response = mockMvc.perform(get(URL + "/{identifier}/sections/{sectionIdentifier}", standard, section).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(response, "$.version");
	}

	private void assertGroupStatus(final String standard, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/groups", standard)
						.header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(expected));
	}

	private void assertReorderStatus(final String standard, final String group, final String body, final int expected) throws Exception {
		mockMvc.perform(post(URL + "/{identifier}/groups/{groupIdentifier}/sections/reorder", standard, group)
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
