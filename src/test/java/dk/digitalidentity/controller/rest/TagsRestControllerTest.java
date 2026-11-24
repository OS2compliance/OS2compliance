package dk.digitalidentity.controller.rest;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.DocumentRevisionInterval;
import dk.digitalidentity.model.entity.enums.DocumentStatus;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.security.SecurityUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class TagsRestControllerTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@Autowired private DocumentDao documentDao;
	@Autowired private SupplierDao supplierDao;
	@Autowired private TagDao tagDao;
	@Autowired private UserDao userDao;
	@Autowired private ChoiceValueDao choiceValueDao;

	private User responsible;
	private User outsider;
	private Document document;
	private Tag tag;

	@BeforeEach
	void setup() {
		responsible = user("Anna Ansvarlig");
		outsider = user("Uden Tilknytning");

		tag = new Tag();
		tag.setValue("Tag");
		tag = tagDao.save(tag);

		document = new Document();
		document.setName("Dokument");
		document.setDocumentType(choiceValueDao.findByIdentifier("document-type-other-123456").orElseThrow());
		document.setStatus(DocumentStatus.NOT_STARTED);
		document.setRevisionInterval(DocumentRevisionInterval.NONE);
		document.setResponsibleUser(responsible);
		document = documentDao.save(document);
	}

	@Test
	public void responsibleUserCanAddTag() throws Exception {
		mockMvc.perform(add("document", document.getId()).with(as(responsible)))
				.andExpect(status().isOk());
	}

	@Test
	public void userWithoutRelationCannotAddTag() throws Exception {
		mockMvc.perform(add("document", document.getId()).with(as(outsider)))
				.andExpect(status().isForbidden());
	}

	/** Leverandører må redigeres af alle brugere, men ikke af begrænsede brugere. */
	@Test
	public void userCanTagSupplierWithoutBeingResponsible() throws Exception {
		mockMvc.perform(add("supplier", supplier().getId()).with(as(outsider)))
				.andExpect(status().isOk());
	}

	@Test
	public void limitedUserCannotTagSupplierWithoutBeingResponsible() throws Exception {
		mockMvc.perform(add("supplier", supplier().getId()).with(as(outsider, SecurityUtil.getLimitedUserRoles())))
				.andExpect(status().isForbidden());
	}

	@Test
	public void responsibleUserCanRemoveTag() throws Exception {
		document.getTags().add(tag);

		mockMvc.perform(remove().with(as(responsible)))
				.andExpect(status().isOk());
	}

	@Test
	public void userWithoutRelationCannotRemoveTag() throws Exception {
		mockMvc.perform(remove().with(as(outsider)))
				.andExpect(status().isForbidden());
	}

	private MockHttpServletRequestBuilder remove() {
		return delete("/rest/tags/{tagId}/remove/document/{id}", tag.getId(), document.getId())
				.with(csrf().asHeader());
	}

	private MockHttpServletRequestBuilder add(final String targetType, final Long targetId) {
		return post("/rest/tags/add/{type}/{id}", targetType, targetId)
				.with(csrf().asHeader())
				.contentType(MediaType.APPLICATION_JSON)
				.content("[" + tag.getId() + "]");
	}

	private Supplier supplier() {
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");
		supplier.setResponsibleUser(responsible);
		return supplierDao.save(supplier);
	}

	private static RequestPostProcessor as(final User user) {
		return as(user, SecurityUtil.getUserRoles());
	}

	private static RequestPostProcessor as(final User user, final Set<String> roles) {
		final Set<SamlGrantedAuthority> authorities = roles.stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet());
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(user.getUuid(), null, authorities);
		auth.setDetails(TokenUser.builder()
				.cvr("1234556")
				.username(user.getUuid())
				.build());
		return authentication(auth);
	}

	private User user(final String name) {
		final User user = new User();
		user.setName(name);
		user.setActive(true);
		return userDao.save(user);
	}
}
