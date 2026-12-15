package dk.digitalidentity.controller.mvc;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.PrecautionDao;
import dk.digitalidentity.dao.StandardSectionDao;
import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Precaution;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.DocumentRevisionInterval;
import dk.digitalidentity.model.entity.enums.DocumentStatus;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.FieldVisibilityService;
import jakarta.persistence.EntityManager;

/**
 * One hidden field per module for the modules without a test class of their own: the field is rendered with d-none,
 * keeps its stored value, and a shown field next to it is untouched.
 */
@Transactional
@AutoConfigureMockMvc
public class ModuleFieldVisibilityTest extends BaseIntegrationTest {
	@Autowired private MockMvc mockMvc;
	@Autowired private FieldVisibilityService fieldVisibilityService;
	@Autowired private ChoiceService choiceService;
	@Autowired private EntityManager entityManager;
	@Autowired private SupplierDao supplierDao;
	@Autowired private DocumentDao documentDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private PrecautionDao precautionDao;
	@Autowired private DPIAService dpiaService;
	@Autowired private StandardTemplateDao standardTemplateDao;
	@Autowired private StandardTemplateSectionDao standardTemplateSectionDao;
	@Autowired private StandardSectionDao standardSectionDao;
	@Autowired private UserDao userDao;

	@Test
	public void supplierViewAndEditDialog() throws Exception {
		// required by the view and not seeded in tests
		choiceService.save(ChoiceList.builder().identifier("dp-supplier-accept-list").name("Accept").multiSelect(false).customizable(false).build());
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");
		supplier.setCvr("12345678");
		supplier.setContact("Kontaktperson");
		supplierDao.save(supplier);
		fieldVisibilityService.setHiddenKeys(FieldModule.SUPPLIER, List.of("cvr"));

		mockMvc.perform(get("/suppliers/{id}", supplier.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3 d-none\">\\s*<label for=\"cvr\".*?value=\"12345678\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3\">\\s*<label for=\"country\"\\s*class=\"col-sm-3 col-form-label\">Kontakt</label>.*")));

		mockMvc.perform(get("/suppliers/form").param("id", supplier.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"cvr\".*?value=\"12345678\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3\">\\s*<label for=\"kontakt\".*")));
	}

	@Test
	public void documentView() throws Exception {
		final Document document = new Document();
		document.setName("Dokument");
		document.setDescription("Gemt beskrivelse");
		document.setDocumentType(choiceValueDao.findByIdentifier("document-type-other-123456").orElseThrow());
		document.setStatus(DocumentStatus.NOT_STARTED);
		document.setRevisionInterval(DocumentRevisionInterval.NONE);
		document.setResponsibleUser(user());
		documentDao.save(document);
		fieldVisibilityService.setHiddenKeys(FieldModule.DOCUMENT, List.of("description"));

		mockMvc.perform(get("/documents/{id}", document.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3 d-none\">\\s*<label for=\"description\".*?Gemt beskrivelse.*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mb-3\">\\s*<label for=\"version\".*")));
	}

	@Test
	public void dpiaEditDialogAndComment() throws Exception {
		// required by the view and not seeded in tests
		if (choiceService.findChoiceList("dpia-quality-checklist").isEmpty()) {
			choiceService.save(ChoiceList.builder().identifier("dpia-quality-checklist").name("Kvalitetstjek").multiSelect(true).customizable(false).build());
		}
		final DPIA dpia = dpiaService.create(List.of(), "Konsekvensanalyse", null, null, null);
		dpia.setComment("Gemt kommentar");
		fieldVisibilityService.setHiddenKeys(FieldModule.DPIA, List.of("userUpdatedDate", "comment"));

		mockMvc.perform(get("/dpia/{id}/edit", dpia.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"editUserUpdateDateField\".*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3\" id=\"assetSelectRow\">.*")));

		mockMvc.perform(get("/dpia/{id}", dpia.getId()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<textarea(?=[^>]*id=\"dpiaCommentArea\")(?=[^>]*class=\"[^\"]*\\bd-none\\b)[^>]*>Gemt kommentar</textarea>.*")));
	}

	@Test
	public void precautionEditDialog() throws Exception {
		final Precaution precaution = new Precaution();
		precaution.setName("Foranstaltning");
		precaution.setDescription("Gemt beskrivelse");
		precautionDao.save(precaution);
		fieldVisibilityService.setHiddenKeys(FieldModule.PRECAUTION, List.of("description"));

		mockMvc.perform(get("/precautions/form").param("id", precaution.getId().toString()))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-4 d-none\">\\s*<label for=\"description\".*?>Gemt beskrivelse</textarea>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-4\">\\s*<label for=\"name\".*")));
	}

	@Test
	public void supportingStandardHidesTheWholeColumn() throws Exception {
		final StandardTemplate template = standardTemplateDao.save(StandardTemplate.builder()
				.identifier("synlighed").name("Synlighed").supporting(true).standardTemplateSections(new ArrayList<>()).build());
		final StandardTemplateSection group = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("synlighed_1").section("1").description("Gruppe").sortKey(1).standardTemplate(template).build());
		final StandardTemplateSection child = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier("synlighed_1_1").section("1.1").description("Krav").sortKey(1).parent(group).build());
		final StandardSection section = new StandardSection();
		section.setTemplateSection(child);
		section.setName("1.1 Krav");
		section.setStatus(StandardSectionStatus.NOT_STARTED);
		section.setSelected(true);
		section.setReason("Gemt note");
		standardSectionDao.save(section);
		entityManager.flush();
		entityManager.clear();
		fieldVisibilityService.setHiddenKeys(FieldModule.STANDARD, List.of("reason"));

		mockMvc.perform(get("/standards/supporting/{id}", "synlighed"))
				.andExpect(status().isOk())
				// header, group row and requirement row
				.andExpect(content().string(matchesPattern("(?s).*<th class=\"col-lg-5 d-none\">Note</th>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"bg-light\">\\s*<td[^>]*>1 Gruppe</td>\\s*<td></td>\\s*<td class=\"d-none\"></td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<td id=\"reasonTD0\\.0\"[^>]*class=\"d-none\">Gemt note</td>.*")))
				// a shown column is untouched
				.andExpect(content().string(matchesPattern("(?s).*<th class=\"col-lg-1\">Senest redigeret</th>.*")));
	}

	private User user() {
		final User user = new User();
		user.setName("Ansvarlig");
		user.setActive(true);
		return userDao.save(user);
	}
}
