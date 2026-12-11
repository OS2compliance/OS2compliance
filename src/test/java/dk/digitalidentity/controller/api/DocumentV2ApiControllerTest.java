package dk.digitalidentity.controller.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.DocumentRevisionInterval;
import dk.digitalidentity.model.entity.enums.DocumentStatus;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.DocumentService;
import dk.digitalidentity.service.RelationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class DocumentV2ApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v2/documents";

	@Autowired private MockMvc mockMvc;
	@MockitoBean private ApiClientService apiClientService;
	@Autowired private DocumentDao documentDao;
	@Autowired private DocumentService documentService;
	@Autowired private RelationService relationService;
	@Autowired private UserDao userDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private ObjectMapper objectMapper;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
	}

	// The year wheel reads the revision check, and older documents carry a copy that says otherwise.
	@Test
	public void yearWheelFlag_followsTheRevisionCheckThroughReadAndUpdate() throws Exception {
		final Document document = documentWithCheck("Politik", true);
		document.setIncludeInYearWheel(false);

		final String read = mockMvc.perform(get(URL + "/" + document.getId()).header("ApiKey", "dummy"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(document.getId()))
				.andExpect(jsonPath("$.includeInYearWheel").value(true))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		mockMvc.perform(get(URL).param("pageSize", "500").header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.content[?(@.id == " + document.getId() + ")].includeInYearWheel").value(true));

		// A client built before the field existed sends the document back without it.
		final ObjectNode withoutFlag = (ObjectNode) objectMapper.readTree(read);
		withoutFlag.remove("includeInYearWheel");
		update(document, withoutFlag);
		mockMvc.perform(get(URL + "/" + document.getId()).header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.includeInYearWheel").value(true));

		update(document, withoutFlag.put("includeInYearWheel", false));
		mockMvc.perform(get(URL + "/" + document.getId()).header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.includeInYearWheel").value(false));
	}

	// Another document's check can be related to a document that has none of its own.
	@Test
	public void yearWheelFlag_leavesAnotherDocumentsCheckAlone() throws Exception {
		final Document policy = documentWithCheck("Politik", true);
		final Document guideline = document("Retningslinje");
		relationService.addRelation(documentService.findRelatedCheckTask(policy), guideline);

		mockMvc.perform(get(URL).param("pageSize", "500").header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.content[?(@.id == " + policy.getId() + ")].includeInYearWheel").value(true))
				.andExpect(jsonPath("$.content[?(@.id == " + guideline.getId() + ")].includeInYearWheel").value(false));

		final ObjectNode read = (ObjectNode) objectMapper.readTree(mockMvc.perform(get(URL + "/" + guideline.getId()).header("ApiKey", "dummy"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
		update(guideline, read.put("includeInYearWheel", false));
		mockMvc.perform(get(URL + "/" + policy.getId()).header("ApiKey", "dummy"))
				.andExpect(jsonPath("$.includeInYearWheel").value(true));
	}

	private Document documentWithCheck(final String name, final boolean inYearWheel) {
		final Document document = document(name);
		documentService.createAssociatedCheck(document, inYearWheel);
		return document;
	}

	private Document document(final String name) {
		final User responsible = userDao.save(User.builder().active(true).uuid(UUID.randomUUID().toString())
				.userId("ansvarlig-" + name).name("Anna Ansvarlig").build());
		final Document document = new Document();
		document.setName(name);
		document.setDocumentType(choiceValueDao.findByIdentifier("document-type-other-123456").orElseThrow());
		document.setStatus(DocumentStatus.READY);
		document.setRevisionInterval(DocumentRevisionInterval.YEARLY);
		document.setNextRevision(LocalDate.now().plusMonths(6));
		document.setResponsibleUser(responsible);
		return documentDao.save(document);
	}

	private void update(final Document document, final ObjectNode body) throws Exception {
		body.put("version", documentDao.findById(document.getId()).orElseThrow().getVersion());
		mockMvc.perform(put(URL + "/" + document.getId()).header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON)
						.content(body.toString()))
				.andExpect(status().isNoContent());
	}
}
