package dk.digitalidentity.service;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.DocumentDao;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.dao.TaskDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.dao.kle.KLEMainGroupDao;
import dk.digitalidentity.model.dto.RelationDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.data_processing.DataProcessingInfoReceiver;
import dk.digitalidentity.model.entity.data_processing.enums.ReceiverLocation;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.DeletionProcedure;
import dk.digitalidentity.model.entity.enums.InformationObligationStatus;
import dk.digitalidentity.model.entity.enums.InformationPassedOn;
import dk.digitalidentity.model.entity.enums.LoggingProcedure;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.UserManagementProcedure;
import dk.digitalidentity.model.entity.kle.KLEMainGroup;
import dk.digitalidentity.security.SecurityUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link RegisterService#copy}
 */
@Transactional
public class RegisterServiceCopyTest extends BaseIntegrationTest {
	@Autowired
	private RegisterService registerService;
	@Autowired
	private RelationService relationService;
	@Autowired
	private AssetService assetService;
	@Autowired
	private UserDao userDao;
	@Autowired
	private OrganisationUnitDao ouDao;
	@Autowired
	private TagDao tagDao;
	@Autowired
	private ChoiceValueDao choiceValueDao;
	@Autowired
	private SupplierDao supplierDao;
	@Autowired
	private DocumentDao documentDao;
	@Autowired
	private TaskDao taskDao;
	@Autowired
	private KLEMainGroupDao kleMainGroupDao;
	@PersistenceContext
	private EntityManager em;

	@Test
	public void copiesContentFields() {
		final Register source = sourceRegister();

		final Register copy = registerService.copy(source, "Kopi af Original");

		assertThat(copy.getId()).isNotNull().isNotEqualTo(source.getId());
		assertThat(copy.getName()).isEqualTo("Kopi af Original");
		assertThat(copy).usingRecursiveComparison()
				.comparingOnlyFields("description", "purpose", "purposeNotes", "criticality", "securityPrecautions",
						"informationResponsible", "emergencyPlanLink", "informationObligation", "informationObligationDesc",
						"consent", "gdprChoices", "supplementalLegalBasis", "otherLegalReferences", "oldRegisterRegarding")
				.isEqualTo(source);
		assertThat(copy.getStatus()).isEqualTo(source.getStatus());
		assertThat(copy.getRegisterRegarding()).containsExactlyInAnyOrderElementsOf(source.getRegisterRegarding());
	}

	@Test
	public void doesNotCopyPackageName() {
		final Register source = sourceRegister();

		assertThat(registerService.copy(source, "Kopi").getPackageName()).isNull();
	}

	@Test
	public void copiesResponsiblesDepartmentsTagsAndKle() {
		final Register source = sourceRegister();

		final Register copy = registerService.copy(source, "Kopi");

		assertThat(copy.getResponsibleUsers()).isNotEmpty().containsExactlyElementsOf(source.getResponsibleUsers());
		assertThat(copy.getCustomResponsibleUsers()).isNotEmpty().containsExactlyElementsOf(source.getCustomResponsibleUsers());
		assertThat(copy.getResponsibleOus()).isNotEmpty().containsExactlyElementsOf(source.getResponsibleOus());
		assertThat(copy.getDepartments()).isNotEmpty().containsExactlyElementsOf(source.getDepartments());
		assertThat(copy.getTags()).isNotEmpty().containsExactlyInAnyOrderElementsOf(source.getTags());
		assertThat(copy.getKleMainGroups()).isNotEmpty().containsExactlyInAnyOrderElementsOf(source.getKleMainGroups());
	}

	@Test
	public void copiesDataProcessingAsNewObjects() {
		final Register source = sourceRegister();

		final Register copy = registerService.copy(source, "Kopi");
		em.flush();
		em.clear();

		final DataProcessing original = registerService.findById(source.getId()).orElseThrow().getDataProcessing();
		final DataProcessing copied = registerService.findById(copy.getId()).orElseThrow().getDataProcessing();
		assertThat(copied.getId()).isNotEqualTo(original.getId());
		assertThat(copied.getAccessWhoIdentifiers()).containsExactly("who-1");
		assertThat(copied.getAccessCountIdentifier()).isEqualTo("count-1");
		assertThat(copied.getPersonCountIdentifier()).isEqualTo("person-count-1");
		assertThat(copied.getTypesOfPersonalInformationFreetext()).isEqualTo("Fritekst");
		assertThat(copied.getStorageTimeIdentifiers()).containsExactlyInAnyOrder("storage-1", "storage-2");
		assertThat(copied.getDeletionProcedure()).isEqualTo(DeletionProcedure.YES);
		assertThat(copied.getDeletionProcedureLink()).isEqualTo("https://example.com/sletning");
		assertThat(copied.getElaboration()).isEqualTo("Uddybning");
		assertThat(copied.isDeletionAppliesToAll()).isTrue();
		assertThat(copied.getManagementProcedure()).isEqualTo(UserManagementProcedure.NO);
		assertThat(copied.getUserManagementProcedureLink()).isEqualTo("https://example.com/brugere");
		assertThat(copied.getLoggingProcedure()).isEqualTo(LoggingProcedure.UNKNOWN);
		assertThat(copied.getLoggingProcedureLink()).isEqualTo("https://example.com/log");
		assertThat(copied.getRemarks()).isEqualTo("Bemærkninger");

		assertThat(copied.getRegisteredCategories()).singleElement().satisfies(category -> {
			assertThat(category.getId()).isNotEqualTo(original.getRegisteredCategories().getFirst().getId());
			assertThat(category.getPersonCategoriesRegisteredIdentifier()).isEqualTo("category-1");
			assertThat(category.getPersonCategoriesInformationIdentifiers()).containsExactly("info-1");
			assertThat(category.getInformationPassedOn()).isEqualTo(InformationPassedOn.YES);
			assertThat(category.getReceiverComment()).isEqualTo("Kommentar til modtagere");
			assertThat(category.getNote()).isEqualTo("Note");
			assertThat(category.getInformationReceivers()).singleElement().satisfies(receiver -> {
				assertThat(receiver.getReceiverLocation()).isEqualTo(ReceiverLocation.OUTSIDE_EU);
				assertThat(receiver.getChoiceValue().getIdentifier()).isEqualTo("test-receiver");
			});
		});
	}

	@Test
	public void changesToTheCopyDoNotAffectTheOriginal() {
		final Register source = sourceRegister();
		final Register copy = registerService.copy(source, "Kopi");

		copy.setDescription("Ændret på kopien");
		copy.getResponsibleUsers().clear();
		copy.getTags().clear();
		copy.getDataProcessing().setElaboration("Ændret uddybning");
		copy.getDataProcessing().getRegisteredCategories().clear();
		em.flush();
		em.clear();

		final Register original = registerService.findById(source.getId()).orElseThrow();
		assertThat(original.getDescription()).isEqualTo("Beskrivelse");
		assertThat(original.getResponsibleUsers()).hasSize(1);
		assertThat(original.getTags()).hasSize(1);
		assertThat(original.getDataProcessing().getElaboration()).isEqualTo("Uddybning");
		assertThat(original.getDataProcessing().getRegisteredCategories()).hasSize(1);
	}

	@Test
	public void copyGetsItsOwnEmptyConsequenceAssessment() {
		final Register source = sourceRegister();

		final Register copy = registerService.copy(source, "Kopi");

		assertThat(copy.getConsequenceAssessment()).isNotNull().isNotSameAs(source.getConsequenceAssessment());
		assertThat(copy.getConsequenceAssessment().getConfidentialityRegistered()).isNull();
		assertThat(copy.getConsequenceAssessment().getRegisteredReason()).isNull();
		assertThat(source.getConsequenceAssessment().getConfidentialityRegistered()).isEqualTo(3);
	}

	@Test
	public void copyIsCreatedByTheCurrentUserToday() {
		final Register copy = registerService.copy(sourceRegister(), "Kopi");

		assertThat(copy.getCreatedBy()).isEqualTo(SecurityUtil.getLoggedInUserUuid());
		assertThat(copy.getCreatedAt().toLocalDate()).isEqualTo(LocalDate.now());
	}

	@Test
	public void relatesCopyToAssetsSuppliersAndDocumentsWithProperties() {
		final Register source = sourceRegister();
		relationService.relate(source, asset(), Map.of("riskScale", "50"));
		relationService.relate(source, supplier("Leverandør"), Map.of());
		relationService.relate(source, document("Dokument"), Map.of());
		relationService.relate(source, task(), Map.of());

		final Register copy = registerService.copy(source, "Kopi");

		final Map<RelationType, List<String>> related = relationService.findAllRelatedTo(copy).stream()
				.collect(Collectors.groupingBy(Relatable::getRelationType, Collectors.mapping(Relatable::getName, Collectors.toList())));
		assertThat(related).containsOnlyKeys(RelationType.ASSET, RelationType.SUPPLIER, RelationType.DOCUMENT);
		assertThat(related.get(RelationType.ASSET)).containsExactly("Aktiv");
		assertThat(related.get(RelationType.SUPPLIER)).containsExactly("Leverandør");
		assertThat(related.get(RelationType.DOCUMENT)).containsExactly("Dokument");

		final List<RelationDTO<Register, Relatable>> assetRelations = relationService.findRelations(copy, RelationType.ASSET);
		assertThat(assetRelations).singleElement()
				.satisfies(relation -> assertThat(relation.getProperties()).containsEntry("riskScale", "50"));

		assertThat(relationService.findAllRelatedTo(source)).hasSize(4);
	}

	@Test
	public void skipsDeletedRelatedEntities() {
		final Register source = sourceRegister();
		final Document deleted = document("Slettet");
		relationService.relate(source, document("Beholdt"), Map.of());
		relationService.relate(source, deleted, Map.of());
		deleted.setDeleted(true);

		final Register copy = registerService.copy(source, "Kopi");

		assertThat(relationService.findAllRelatedTo(copy)).extracting(Relatable::getName).containsExactly("Beholdt");
	}

	private Register sourceRegister() {
		final ChoiceValue regarding = choiceValueDao.save(ChoiceValue.builder().identifier("test-regarding").caption("Omhandler").build());
		final KLEMainGroup mainGroup = kleMainGroupDao.save(KLEMainGroup.builder().mainGroupNumber("99").title("Testgruppe").build());

		final Register register = new Register();
		register.setName("Original");
		register.setPackageName("kl_article30");
		register.setDescription("Beskrivelse");
		register.setPurpose("Formål");
		register.setPurposeNotes("Noter til formål");
		register.setCriticality(Criticality.CRITICAL);
		register.setSecurityPrecautions("Sikkerhedsforanstaltninger");
		register.setInformationResponsible("Ansvarlig for oplysningspligt");
		register.setEmergencyPlanLink("https://example.com/beredskab");
		register.setInformationObligation(InformationObligationStatus.YES);
		register.setInformationObligationDesc("Oplysningspligt");
		register.setConsent("Samtykke");
		register.setStatus(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID).orElseThrow());
		register.setGdprChoices(new HashSet<>(Set.of("gdpr-1", "gdpr-2")));
		register.setSupplementalLegalBasis("Supplerende hjemmel");
		register.setOtherLegalReferences("Andre lovhenvisninger");
		register.setOldRegisterRegarding("Gammel omhandler");
		register.setRegisterRegarding(new LinkedHashSet<>(Set.of(regarding)));
		register.setResponsibleUsers(new ArrayList<>(List.of(user("Ansvarlig"))));
		register.setCustomResponsibleUsers(new ArrayList<>(List.of(user("Udfylder"))));
		register.setResponsibleOus(new ArrayList<>(List.of(ou("Afdeling"))));
		register.setDepartments(new ArrayList<>(List.of(ou("Forvaltning"))));
		register.setTags(new HashSet<>(Set.of(tagDao.save(Tag.builder().value("Test-tag").build()))));
		register.setKleMainGroups(new HashSet<>(Set.of(mainGroup)));
		register.setDataProcessing(dataProcessing());

		final Register saved = registerService.save(register);
		saved.getConsequenceAssessment().setConfidentialityRegistered(3);
		saved.getConsequenceAssessment().setRegisteredReason("Begrundelse");
		return saved;
	}

	private DataProcessing dataProcessing() {
		final ChoiceValue receiverChoice = choiceValueDao.save(ChoiceValue.builder().identifier("test-receiver").caption("Modtager").build());

		final DataProcessing dataProcessing = new DataProcessing();
		dataProcessing.setAccessWhoIdentifiers(new HashSet<>(Set.of("who-1")));
		dataProcessing.setAccessCountIdentifier("count-1");
		dataProcessing.setPersonCountIdentifier("person-count-1");
		dataProcessing.setTypesOfPersonalInformationFreetext("Fritekst");
		dataProcessing.setStorageTimeIdentifiers(new HashSet<>(Set.of("storage-1", "storage-2")));
		dataProcessing.setDeletionProcedure(DeletionProcedure.YES);
		dataProcessing.setDeletionProcedureLink("https://example.com/sletning");
		dataProcessing.setElaboration("Uddybning");
		dataProcessing.setDeletionAppliesToAll(true);
		dataProcessing.setManagementProcedure(UserManagementProcedure.NO);
		dataProcessing.setUserManagementProcedureLink("https://example.com/brugere");
		dataProcessing.setLoggingProcedure(LoggingProcedure.UNKNOWN);
		dataProcessing.setLoggingProcedureLink("https://example.com/log");
		dataProcessing.setRemarks("Bemærkninger");

		final DataProcessingCategoriesRegistered category = DataProcessingCategoriesRegistered.builder()
				.dataProcessing(dataProcessing)
				.personCategoriesRegisteredIdentifier("category-1")
				.personCategoriesInformationIdentifiers(new HashSet<>(Set.of("info-1")))
				.informationPassedOn(InformationPassedOn.YES)
				.receiverComment("Kommentar til modtagere")
				.note("Note")
				.build();
		category.getInformationReceivers().add(DataProcessingInfoReceiver.builder()
				.receiverLocation(ReceiverLocation.OUTSIDE_EU)
				.choiceValue(receiverChoice)
				.dataProcessingCategoriesRegistered(category)
				.build());
		dataProcessing.getRegisteredCategories().add(category);
		return dataProcessing;
	}

	private Asset asset() {
		final Supplier supplier = new Supplier();
		supplier.setName("Aktivets leverandør");

		final Asset asset = new Asset();
		asset.setName("Aktiv");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.NOT_RELEVANT);
		asset.setSupplier(supplierDao.save(supplier));
		asset.getResponsibleUsers().add(user("Aktivansvarlig"));
		final Asset saved = assetService.create(asset);
		em.flush();
		return saved;
	}

	private Supplier supplier(final String name) {
		final Supplier supplier = new Supplier();
		supplier.setName(name);
		return supplierDao.save(supplier);
	}

	private Document document(final String name) {
		final Document document = new Document();
		document.setName(name);
		document.setResponsibleUser(user("Dokumentansvarlig"));
		return documentDao.save(document);
	}

	private Task task() {
		final Task task = new Task();
		task.setName("Opgave");
		task.setTaskType(TaskType.TASK);
		task.setDescription("Beskrivelse af opgave");
		task.setResponsibleUsers(Set.of(user("Opgaveansvarlig")));
		task.setResponsibleOu(ou("Opgaveafdeling"));
		task.setNextDeadline(LocalDate.now().plusMonths(1));
		return taskDao.save(task);
	}

	private User user(final String name) {
		return userDao.save(User.builder()
				.uuid(UUID.randomUUID().toString())
				.userId(UUID.randomUUID().toString().substring(0, 8))
				.name(name)
				.build());
	}

	private OrganisationUnit ou(final String name) {
		return ouDao.save(OrganisationUnit.builder()
				.uuid(UUID.randomUUID().toString())
				.name(name)
				.active(true)
				.build());
	}
}
