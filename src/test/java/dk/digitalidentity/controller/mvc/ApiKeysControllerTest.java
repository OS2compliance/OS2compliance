package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.AssetFieldOwnershipService;
import dk.digitalidentity.service.AssetService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class ApiKeysControllerTest extends BaseIntegrationTest {
	@Autowired
	private MockMvc mockMvc;
	@PersistenceContext
	private EntityManager entityManager;
	@Autowired
	private ApiClientDao apiClientDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private AssetService assetService;
	@Autowired
	private AssetFieldOwnershipService assetFieldOwnershipService;

	@Test
	public void newKeyIsShownOnceAndNotInTheList() throws Exception {
		final String key = (String) mockMvc.perform(post("/developer/apikeys").with(csrf().asHeader())
					.param("name", " Integration ").param("readOnly", "true"))
				.andExpect(redirectedUrl("/developer/apikeys"))
				.andReturn().getFlashMap().get("newApiKey");

		final ApiClient client = apiClientDao.findByApiKey(key).orElseThrow();
		assertThat(client.getName()).isEqualTo("Integration");
		assertThat(client.isReadOnly()).isTrue();

		mockMvc.perform(get("/developer/apikeys"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Integration")))
				.andExpect(content().string(not(containsString(key))));
	}

	@Test
	public void renewedKeyReplacesTheOldOneAndKeepsTheLocks() throws Exception {
		final ApiClient client = apiClientDao.save(ApiClient.builder().name("Kildesystem").apiKey(UUID.randomUUID().toString()).build());
		final String oldKey = client.getApiKey();
		final Asset asset = new Asset();
		asset.setName("Aktiv fra kildesystem");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAiStatus(ContainsAITechnologyEnum.NO);
		final Asset saved = assetService.create(asset);
		assetFieldOwnershipService.maintain(saved, client.getId(), Set.of(OwnableAssetField.DESCRIPTION));

		final String newKey = (String) mockMvc.perform(post("/developer/apikeys/{id}/renew", client.getId()).with(csrf().asHeader()))
				.andExpect(redirectedUrl("/developer/apikeys"))
				.andReturn().getFlashMap().get("newApiKey");

		assertThat(apiClientDao.findByApiKey(oldKey)).isEmpty();
		assertThat(apiClientDao.findByApiKey(newKey).orElseThrow().getId()).isEqualTo(client.getId());
		assertThat(assetFieldOwnershipService.lockedForCurrentUser(saved)).containsOnlyKeys(OwnableAssetField.DESCRIPTION);
	}

	@Test
	public void onlyAPngOrJpegIsSavedAsIcon() throws Exception {
		final ApiClient client = apiClientDao.save(ApiClient.builder().name("Kildesystem").apiKey(UUID.randomUUID().toString()).build());
		final byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

		mockMvc.perform(multipart("/developer/apikeys/{id}", client.getId())
					.file(new MockMultipartFile("icon", "ikon.png", "image/png", "<svg onload=alert(1)>".getBytes()))
					.param("name", "Kildesystem").with(csrf().asHeader()))
				.andExpect(flash().attribute("invalidIcon", true));
		mockMvc.perform(get("/apiclients/{id}/icon", client.getId()).with(ordinaryUser()))
				.andExpect(status().isNotFound());

		mockMvc.perform(multipart("/developer/apikeys/{id}", client.getId())
					.file(new MockMultipartFile("icon", "ikon.png", "image/png", png))
					.param("name", "Kildesystem").with(csrf().asHeader()))
				.andExpect(flash().attributeCount(0));
		entityManager.flush();
		entityManager.clear();
		mockMvc.perform(get("/apiclients/{id}/icon", client.getId()).with(ordinaryUser()))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andExpect(content().bytes(png));
	}

	private static RequestPostProcessor ordinaryUser() {
		final Set<SamlGrantedAuthority> roles = Stream.of(Roles.USER, Roles.READ_OWNER_ONLY).map(SamlGrantedAuthority::new).collect(Collectors.toSet());
		return authentication(new UsernamePasswordAuthenticationToken("bruger", null, roles));
	}

	@Test
	public void adminModuleRoleAloneCannotCreateKeys() throws Exception {
		final long before = apiClientDao.count();
		final Set<SamlGrantedAuthority> roles = Stream.concat(SecurityUtil.getUserRoles().stream(), Stream.of(Roles.SECTION_ADMIN))
				.map(SamlGrantedAuthority::new).collect(Collectors.toSet());

		mockMvc.perform(post("/developer/apikeys").with(csrf().asHeader())
					.with(authentication(new UsernamePasswordAuthenticationToken("bruger", null, roles)))
					.param("name", "Integration"))
				.andExpect(status().isForbidden());

		assertThat(apiClientDao.count()).isEqualTo(before);
	}
}
