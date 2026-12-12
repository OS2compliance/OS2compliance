package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.NextInspection;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.AssetOversightService;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class AssetOversightApiControllerTest extends BaseIntegrationTest {
	private static final String URL = "/api/v1/assets/{id}/oversights";
	private static final String USER_UUID = "20000000-0000-0000-0000-000000000002";
	private static final String MODEL = "supervision-model-isae-3000-123456";

	@Autowired private MockMvc mockMvc;
	@MockitoBean private ApiClientService apiClientService;
	@Autowired private UserDao userDao;
	@Autowired private AssetDao assetDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private AssetOversightService assetOversightService;
	@Autowired private RelationService relationService;
	@Autowired private EntityManager entityManager;

	private User user;

	@BeforeEach
	public void setup() {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		user = userDao.save(User.builder().active(true).uuid(USER_UUID).userId("abc").name("Anders Bording Carlsen").build());
	}

	@Test
	public void theApiRegistersTheSameOversightAsTheUserInterface() throws Exception {
		final Asset viaUi = assetWithOversightTask(NextInspection.YEAR);
		final Asset viaApi = assetWithOversightTask(NextInspection.YEAR);
		final ChoiceValue model = choiceValueDao.findByIdentifier(MODEL).orElseThrow();
		flushAndClear();

		mockMvc.perform(post("/assets/oversight/edit").with(csrf().asHeader())
						.param("assetIds", String.valueOf(viaUi.getId()))
						.param("responsibleUser", USER_UUID)
						.param("supervisionModelId", String.valueOf(model.getId()))
						.param("conclusion", "Alt i orden")
						.param("status", "GREEN")
						.param("dbsLink", "https://dbs/rapport")
						.param("internalDocumentationLink", "https://intern/tilsyn")
						.param("creationDate", "02/11-2026")
						.param("redirect", "assets"))
				.andDo(print()).andExpect(status().is3xxRedirection());
		mockMvc.perform(post(URL, viaApi.getId()).header("ApiKey", "dummy")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
							{ "responsibleUser": { "uuid": "%s" }, "supervisionModel": { "identifier": "%s" }, "conclusion": "Alt i orden",
							  "status": "GREEN", "dbsLink": "https://dbs/rapport", "internalDocumentationLink": "https://intern/tilsyn", "creationDate": "2026-11-02" }
							""".formatted(USER_UUID, MODEL)))
				.andDo(print()).andExpect(status().isCreated());
		flushAndClear();

		final Outcome expected = outcomeOf(viaUi.getId());
		assertEquals(new Outcome(expected.oversights(), LocalDate.parse("2027-11-02"), LocalDate.parse("2027-11-02"),
				List.of("Tilsyn udført|Status: Grøn\nKonklusion: Alt i orden|2026-11-02|abc")), expected);
		assertEquals(expected, outcomeOf(viaApi.getId()));

		mockMvc.perform(get(URL, viaApi.getId()).header("ApiKey", "dummy"))
				.andDo(print()).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].responsibleUser.uuid").value(USER_UUID))
				.andExpect(jsonPath("$[0].supervisionModel.identifier").value(MODEL))
				.andExpect(jsonPath("$[0].status").value("GREEN"))
				.andExpect(jsonPath("$[0].newInspectionDate").value("2027-11-02"));
	}

	@Test
	public void createRejectsInvalidRequestsAndAcceptsALongConclusion() throws Exception {
		final Asset asset = assetWithOversightTask(NextInspection.DATE);
		flushAndClear();

		create(asset.getId(), "{ \"status\": \"GREEN\", \"newInspectionDate\": \"2027-01-01\" }", 400);
		create(asset.getId(), "{ \"responsibleUser\": { \"uuid\": \"findes-ikke\" }, \"status\": \"GREEN\", \"newInspectionDate\": \"2027-01-01\" }", 400);
		create(asset.getId(), "{ \"responsibleUser\": { \"uuid\": \"%s\" }, \"newInspectionDate\": \"2027-01-01\" }".formatted(USER_UUID), 400);
		create(asset.getId(), "{ \"responsibleUser\": { \"uuid\": \"%s\" }, \"status\": \"GREEN\", \"supervisionModel\": { \"identifier\": \"findes-ikke\" }, \"newInspectionDate\": \"2027-01-01\" }".formatted(USER_UUID), 400);
		create(asset.getId(), "{ \"responsibleUser\": { \"uuid\": \"%s\" }, \"status\": \"GREEN\" }".formatted(USER_UUID), 400);
		create(999999999L, "{ \"responsibleUser\": { \"uuid\": \"%s\" }, \"status\": \"GREEN\" }".formatted(USER_UUID), 404);
		flushAndClear();

		assertEquals(new Outcome(List.of(), LocalDate.parse("2026-12-31"), LocalDate.parse("2026-12-31"), List.of()), outcomeOf(asset.getId()));

		create(asset.getId(), "{ \"responsibleUser\": { \"uuid\": \"%s\" }, \"status\": \"GREEN\", \"conclusion\": \"%s\", \"newInspectionDate\": \"2027-06-30\" }"
				.formatted(USER_UUID, "x".repeat(4096)), 201);
		flushAndClear();
		final Outcome outcome = outcomeOf(asset.getId());
		assertEquals(LocalDate.parse("2027-06-30"), outcome.nextInspectionDate());
		assertEquals(List.of("Tilsyn udført|" + ("Status: Grøn\nKonklusion: " + "x".repeat(4096)).substring(0, 2000) + "|" + LocalDate.now() + "|abc"), outcome.logs());
	}

	private void create(final long assetId, final String body, final int expectedStatus) throws Exception {
		mockMvc.perform(post(URL, assetId).header("ApiKey", "dummy").contentType(MediaType.APPLICATION_JSON).content(body))
				.andDo(print()).andExpect(status().is(expectedStatus));
	}

	private record Outcome(List<String> oversights, LocalDate nextInspectionDate, LocalDate taskDeadline, List<String> logs) {
	}

	private Outcome outcomeOf(final long assetId) {
		final Asset asset = assetDao.findById(assetId).orElseThrow();
		final Task task = relationService.findAllRelatedTo(asset).stream()
				.filter(Task.class::isInstance).map(Task.class::cast)
				.findAny().orElseThrow();
		return new Outcome(
				asset.getAssetOversights().stream().map(AssetOversightApiControllerTest::describe).toList(),
				asset.getNextInspectionDate(),
				task.getNextDeadline(),
				task.getLogs().stream().map(log -> String.join("|", log.getName(), log.getComment(), log.getCompleted().toString(), log.getResponsibleUserUserId())).toList());
	}

	private static String describe(final AssetOversight oversight) {
		return String.join("|", oversight.getResponsibleUser().getUuid(), oversight.getSupervisionModel().getIdentifier(), oversight.getConclusion(),
				oversight.getStatus().name(), oversight.getDbsLink(), String.valueOf(oversight.getInternalDocumentationLink()),
				oversight.getCreationDate().toString(), oversight.getNewInspectionDate().toString());
	}

	private Asset assetWithOversightTask(final NextInspection frequency) {
		final Asset asset = new Asset();
		asset.setName("Aktiv med tilsyn");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setSupervisoryModel(choiceValueDao.findByIdentifier(MODEL).orElseThrow());
		asset.setNextInspection(frequency);
		asset.setNextInspectionDate(LocalDate.parse("2026-12-31"));
		asset.setOversightResponsibleUser(user);
		final Asset saved = assetDao.save(asset);
		assetOversightService.createOrUpdateAssociatedOversightCheck(saved);
		return saved;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
