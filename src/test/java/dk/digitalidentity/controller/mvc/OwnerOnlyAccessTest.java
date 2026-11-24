package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.DPIADao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.RegisterDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.TaskDao;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.RegisterService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * En *_OWNER_ONLY-rolle giver kun adgang til poster brugeren er ansvarlig for - rollen alene er ikke nok.
 */
@Transactional
@AutoConfigureMockMvc
public class OwnerOnlyAccessTest extends BaseIntegrationTest {

	@Autowired private MockMvc mockMvc;
	@Autowired private UserDao userDao;
	@Autowired private ThreatAssessmentDao threatAssessmentDao;
	@Autowired private TaskDao taskDao;
	@Autowired private DPIAService dpiaService;
	@Autowired private DPIADao dpiaDao;
	@Autowired private DocumentDao documentDao;
	@Autowired private AssetService assetService;
	@Autowired private AssetDao assetDao;
	@Autowired private SupplierDao supplierDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private RegisterService registerService;
	@Autowired private RegisterDao registerDao;
	@PersistenceContext private EntityManager em;

	private User owner;
	private User outsider;

	@BeforeEach
	void setup() {
		owner = user("Ansvarlig");
		outsider = user("Uden tilknytning");
	}

	static Stream<Arguments> riskAssessmentRequests() {
		return Stream.of(
				Arguments.of(HttpMethod.DELETE, "/risks/{id}"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/edit"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/profile"),
				Arguments.of(HttpMethod.GET, "/risks/{id}/revision"),
				Arguments.of(HttpMethod.GET, "/risks/external/{id}/edit"),
				Arguments.of(HttpMethod.POST, "/risks/{id}/customthreats/create"),
				Arguments.of(HttpMethod.POST, "/risks/{id}/customthreats/edit"));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("riskAssessmentRequests")
	public void outsiderIsRejectedOnRiskAssessment(final HttpMethod method, final String path) throws Exception {
		final Long id = riskAssessment().getId();

		mockMvc.perform(request(method, path, id).with(csrf().asHeader()).with(as(outsider))
						.param("threatType", "Trussel"))
				.andExpect(status().isForbidden());

		flushAndClear();
		final ThreatAssessment reloaded = threatAssessmentDao.findById(id).orElseThrow();
		assertThat(reloaded.isDeleted()).isFalse();
		assertThat(reloaded.getCustomThreats()).isEmpty();
	}

	@Test
	public void responsibleCanDeleteRiskAssessment() throws Exception {
		final Long id = riskAssessment().getId();

		mockMvc.perform(delete("/risks/{id}", id).with(csrf().asHeader()).with(as(owner)))
				.andExpect(status().isOk());

		flushAndClear();
		assertThat(threatAssessmentDao.findById(id).orElseThrow().isDeleted()).isTrue();
	}

	/** Ansvaret tjekkes på den gemte opgave, ikke på de ansvarlige brugeren selv sender med. */
	@Test
	public void outsiderCannotTakeOverTask() throws Exception {
		final Long id = task().getId();

		mockMvc.perform(editTask(id, outsider).with(as(outsider)))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(taskDao.findById(id).orElseThrow().getName()).isEqualTo("Opgave");
	}

	@Test
	public void responsibleCanEditTask() throws Exception {
		final Long id = task().getId();

		mockMvc.perform(editTask(id, owner).with(as(owner)))
				.andExpect(status().is3xxRedirection());

		flushAndClear();
		assertThat(taskDao.findById(id).orElseThrow().getName()).isEqualTo("Rettet opgave");
	}

	@Test
	public void outsiderCannotDeleteDpia() throws Exception {
		final Long id = dpia().getId();

		mockMvc.perform(delete("/rest/dpia/delete/{id}", id).with(csrf().asHeader()).with(as(outsider)))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(dpiaDao.findById(id)).isPresent();
	}

	@Test
	public void responsibleCanDeleteDpia() throws Exception {
		final Long id = dpia().getId();

		mockMvc.perform(delete("/rest/dpia/delete/{id}", id).with(csrf().asHeader()).with(as(owner)))
				.andExpect(status().isOk());

		flushAndClear();
		assertThat(dpiaDao.findById(id)).isEmpty();
	}

	@Test
	public void outsiderCannotDeleteDocument() throws Exception {
		final Long id = document().getId();

		mockMvc.perform(delete("/documents/{id}", id).with(csrf().asHeader()).with(as(outsider)))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(documentDao.findById(id)).isPresent();
	}

	@Test
	public void responsibleCanDeleteDocument() throws Exception {
		final Long id = document().getId();

		mockMvc.perform(delete("/documents/{id}", id).with(csrf().asHeader()).with(as(owner)))
				.andExpect(status().isOk());

		flushAndClear();
		assertThat(documentDao.findById(id)).isEmpty();
	}

	@Test
	public void outsiderCannotDeleteAsset() throws Exception {
		final Long id = asset().getId();

		mockMvc.perform(delete("/assets/{id}", id).with(csrf().asHeader()).with(as(outsider)))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(assetDao.findById(id).orElseThrow().isDeleted()).isFalse();
	}

	@Test
	public void responsibleCanDeleteAsset() throws Exception {
		final Long id = asset().getId();

		mockMvc.perform(delete("/assets/{id}", id).with(csrf().asHeader()).with(as(owner)))
				.andExpect(status().isOk());

		flushAndClear();
		assertThat(assetDao.findById(id).orElseThrow().isDeleted()).isTrue();
	}

	@Test
	public void outsiderCannotDeleteSubSupplier() throws Exception {
		final Asset asset = asset();

		mockMvc.perform(delete("/assets/subsupplier").with(csrf().asHeader()).with(as(outsider))
						.param("id", String.valueOf(asset.getSuppliers().getFirst().getId()))
						.param("asset", asset.getId().toString()))
				.andExpect(status().isForbidden());

		flushAndClear();
		assertThat(assetDao.findById(asset.getId()).orElseThrow().getSuppliers()).hasSize(1);
	}

	/** Et medsendt id må ikke gøre en oprettelse til en overskrivning af en andens post. */
	@Test
	public void creatingRiskAssessmentLeavesExistingUntouched() throws Exception {
		final Long id = riskAssessment().getId();

		mockMvc.perform(post("/risks/create").with(csrf().asHeader())
						.param("id", id.toString())
						.param("name", "Ny risikovurdering")
						.param("threatAssessmentType", "SCENARIO")
						.param("registered", "true"))
				.andExpect(status().is3xxRedirection());

		flushAndClear();
		assertThat(threatAssessmentDao.findById(id).orElseThrow().getName()).isEqualTo("Risikovurdering");
	}

	@Test
	public void creatingRegisterLeavesExistingUntouched() throws Exception {
		final Long id = register().getId();

		mockMvc.perform(post("/registers/create").with(csrf().asHeader())
						.param("id", id.toString())
						.param("name", "Ny behandlingsaktivitet"))
				.andExpect(status().is3xxRedirection());

		flushAndClear();
		assertThat(registerDao.findById(id).orElseThrow().getName()).isEqualTo("Behandlingsaktivitet");
	}

	static Stream<String> overviewRequests() {
		return Stream.of(
				"/risks/dashboard",
				"/rest/risks/dashboard/risk-matrix",
				"/rest/risks/dashboard/risk-matrix/1/1",
				"/rest/risks/dashboard/risk-over-time/2026",
				"/rest/statistic/1",
				"/statistic/chart/asset/1",
				"/statistic/chart/asset/entityList?entityIds=1");
	}

	/** Oversigter går på tværs af alle poster og kræver derfor fuld læseadgang. */
	@ParameterizedTest
	@MethodSource("overviewRequests")
	public void ownerOnlyIsRejectedFromOverviews(final String path) throws Exception {
		mockMvc.perform(get(path).with(as(outsider)))
				.andExpect(status().isForbidden());
	}

	private MockHttpServletRequestBuilder editTask(final Long id, final User responsible) {
		return post("/tasks/edit").with(csrf().asHeader())
				.param("id", id.toString())
				.param("name", "Rettet opgave")
				.param("responsibleUsers", responsible.getUuid())
				.param("nextDeadline", "01/01-2099");
	}

	private Task task() {
		final Task task = new Task();
		task.setName("Opgave");
		task.setNextDeadline(LocalDate.of(2099, 1, 1));
		task.setResponsibleUsers(new HashSet<>(Set.of(owner)));
		return taskDao.save(task);
	}

	private DPIA dpia() throws Exception {
		return dpiaService.create(List.of(), "Konsekvensanalyse", null, owner.getUuid(), null);
	}

	private Document document() {
		final Document document = new Document();
		document.setName("Dokument");
		document.setResponsibleUser(owner);
		return documentDao.save(document);
	}

	private Asset asset() {
		// Leverandøren giver aktivet en underleverandør
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør");

		final Asset asset = new Asset();
		asset.setName("Aktiv");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setSupplier(supplierDao.save(supplier));
		asset.getResponsibleUsers().add(owner);
		final Asset saved = assetService.create(asset);
		em.flush();
		return saved;
	}

	private Register register() {
		final Register register = new Register();
		register.setName("Behandlingsaktivitet");
		register.setStatus(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		return registerService.save(register);
	}

	private ThreatAssessment riskAssessment() {
		final ThreatAssessment assessment = new ThreatAssessment();
		assessment.setName("Risikovurdering");
		assessment.setThreatAssessmentType(ThreatAssessmentType.SCENARIO);
		assessment.setResponsibleUser(owner);
		return threatAssessmentDao.save(assessment);
	}

	private User user(final String name) {
		final User user = new User();
		user.setName(name);
		user.setActive(true);
		return userDao.save(user);
	}

	private void flushAndClear() {
		em.flush();
		em.clear();
	}

	/** Brugerrollen har alle *_OWNER_ONLY-rettigheder. */
	private static RequestPostProcessor as(final User user) {
		final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(user.getUuid(), null,
				SecurityUtil.getUserRoles().stream().map(SamlGrantedAuthority::new).collect(Collectors.toSet()));
		auth.setDetails(TokenUser.builder().cvr("1234556").username(user.getUuid()).build());
		return authentication(auth);
	}
}
