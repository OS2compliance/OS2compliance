package dk.digitalidentity.service;

import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.AssetOversightDao;
import dk.digitalidentity.dao.ChoiceDPIADao;
import dk.digitalidentity.dao.DataProcessingDao;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.grid.AssetGridDao;
import dk.digitalidentity.dao.grid.DBSAssetGridDao;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.api.AssetTypeUpdateEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.ChoiceDPIA;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIAResponseSection;
import dk.digitalidentity.model.entity.DPIAResponseSectionAnswer;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.DataProtectionImpactScreeningAnswer;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.TransferImpactAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.EstimationDTO;
import dk.digitalidentity.model.entity.enums.ForwardInformationToOtherSuppliers;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.RiskAssessment;
import dk.digitalidentity.model.entity.enums.StandardAssetCategory;
import dk.digitalidentity.model.entity.enums.TaskRepetition;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentReportApprovalStatus;
import dk.digitalidentity.model.entity.grid.AssetGrid;
import dk.digitalidentity.model.entity.grid.DBSAssetGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.exporter.HtmlToDocxExporterService;
import dk.digitalidentity.service.model.PlaceholderInfo;
import dk.digitalidentity.service.tag.TagableService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.select.Elements;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextRenderer;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.ASSOCIATED_ASSET_DPIA_PROPERTY;
import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static org.hibernate.internal.util.collections.CollectionHelper.listOf;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssetService implements TagableService<Asset> {
	private final DBSAssetGridDao dbsAssetGridDao;
	private final AssetDao assetDao;
	private final AssetGridDao assetGridDao;
	private final AssetOversightDao assetOversightDao;
	private final RelationService relationService;
	private final ThreatAssessmentDao threatAssessmentDao;
	private final DataProcessingDao dataProcessingDao;
	private final TaskService taskService;
	private final UserService userService;
	private final TemplateEngine templateEngine;
	private final DPIATemplateSectionService dpiaTemplateSectionService;
	private final ChoiceService choiceService;
	private final ChoiceDPIADao choiceDPIADao;
	private final S3Service s3Service;
	private final HtmlToDocxExporterService htmlToDocxExporterService;
	private final NotifyService notifyService;
	private final InactiveAssetTaskService inactiveAssetTaskService;
	private final OrganisationService organisationService;

	public boolean isResponsibleFor(Asset asset) {
		return !asset.getResponsibleUsers().isEmpty() && asset.getResponsibleUsers().stream().map(User::getUuid).anyMatch(uuid -> uuid.equals(SecurityUtil.getPrincipalUuid()));
	}

	public boolean isOwning(Asset asset) {
		boolean isResponsible = isResponsibleFor(asset);
		boolean isManager = asset.getManagers().stream().map(User::getUuid).anyMatch(uuid -> uuid.equals(SecurityUtil.getPrincipalUuid()));
		return isResponsible || isManager;
	}

	/**
	 * True when the asset originates from OS2kitos, either through a live link or through a link that has since
	 * been removed. Fields that are owned by OS2kitos are locked in the UI for these assets, so the same check
	 * must be used when saving, otherwise the locked (and therefore unsubmitted) fields are wiped.
	 */
	public boolean isKitosLinked(final Asset asset) {
		return hasProperty(asset, KitosConstants.KITOS_UUID_PROPERTY_KEY) || isOldKitos(asset);
	}

	/** True when the OS2kitos link has been removed, so the asset is no longer synchronized. */
	public boolean isOldKitos(final Asset asset) {
		return hasProperty(asset, KitosConstants.X_KITOS_USAGE_UUID_PROPERTY_KEY);
	}

	private static boolean hasProperty(final Asset asset, final String key) {
		return asset.getProperties().stream().anyMatch(p -> p.getKey().equals(key));
	}

	public Optional<AssetOversight> getOversight(final Long oversightId) {
		return assetOversightDao.findById(oversightId);
	}

	public Optional<Asset> get(final Long id) {
		return assetDao.findByIdAndDeletedFalse(id);
	}

	public Page<Asset> getPaged(final int pageSize, final int page) {
		return assetDao.findAll(Pageable.ofSize(pageSize).withPage(page));
	}

	/** Fetches what the API returns for the whole page up front, instead of one lookup per asset while mapping. */
	@Transactional(readOnly = true)
	public Page<Asset> getPagedNonDeleted(final int pageSize, final int page) {
		final Page<Asset> assets = assetDao.findNonDeletedAssets(PageRequest.of(page, pageSize));
		if (assets.hasContent()) {
			assetDao.fetchResponsibleUsers(assets.getContent());
			assetDao.fetchManagers(assets.getContent());
			assetDao.fetchOperationResponsibleUsers(assets.getContent());
			assetDao.fetchDepartments(assets.getContent());
			assetDao.fetchSubSuppliers(assets.getContent());
			assetDao.fetchProductLinks(assets.getContent());
			assetDao.fetchProperties(assets.getContent());
		}
		return assets;
	}

	public List<Asset> getAllSortedByName() {
		return assetDao.findByDeletedFalse(Sort.by(Sort.Direction.ASC, "name"));
	}

	public List<Asset> findAllById(final Collection<Long> ids) {
		return assetDao.findAllByIdInAndDeletedFalse(ids);
	}

	public Optional<Asset> findById(final Long id) {
		return assetDao.findByIdAndDeletedFalse(id);
	}

	public Asset create(final Asset asset) {
		final Asset saved = assetDao.save(asset);

		if (saved.getDataProcessing() == null) {
			saved.setDataProcessing(new DataProcessing());
		}
		if (saved.getTia() == null) {
			saved.setTia(new TransferImpactAssessment());
			saved.getTia().setAsset(asset);
		}
		addDefaultSubSupplier(saved);

		if (SecurityUtil.isSystemOrigin()) {
			notifyService.notifyAssetSystemCreated(saved);
		}

		return saved;
	}

	// The single place Asset.active should be toggled from - centralizes the
	// "system-triggered deactivation" notification and the tagging of the asset's open tasks.
	public void setActive(final Asset asset, final boolean active) {
		final boolean wasActive = asset.isActive();
		asset.setActive(active);
		if (wasActive && !active && SecurityUtil.isSystemOrigin()) {
			notifyService.notifyAssetSystemDeactivated(asset);
		}

		if (asset.getId() == null) {
			return;
		}

		if (wasActive && !active) {
			inactiveAssetTaskService.onAssetInactivated(asset);
		}
		else if (!wasActive && active) {
			inactiveAssetTaskService.onAssetReactivated(asset);
		}
	}

	public void update(final Asset asset) {
		addDefaultSubSupplier(asset);
		assetDao.saveAndFlush(asset);
	}

	public void delete(final Asset asset) {
		relationService.deleteRelatedTo(asset.getId());
		dataProcessingDao.delete(asset.getDataProcessing());
		assetDao.delete(asset);
	}

	public Optional<Asset> findByProperty(final String key, final String value) {
		return assetDao.findByPropertyValue(key, value);
	}

	public List<Asset> findWithProperty(final String key) {
		return assetDao.findWithPropertyKey(key);
	}

	public List<Asset> findAllByRelations(final List<Relation> relations) {
		final List<Long> lookupIds = relations.stream()
				.map(r -> r.getRelationAType() == RelationType.ASSET
						? r.getRelationAId()
						: r.getRelationBId())
				.toList();
		return assetDao.findAllById(lookupIds);
	}

	public List<Asset> findRelatedTo(final Register register) {
		final List<Relation> relations = relationService.findRelatedToWithType(register, RelationType.ASSET);
		return findAllByRelations(relations);
	}

	public List<Asset> findBySupplier(final Supplier supplier) {
		return assetDao.findBySupplierAndDeletedFalse(supplier);
	}

	public boolean isEditable(final Asset asset) {
		return SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)
				|| (SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY) && isOwning(asset));
	}

	public boolean isEditable(final List<Asset> assets) {
		boolean responsibleForAnyAsset = assets.stream().anyMatch(this::isOwning);
		return SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) ||
				(SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY) && responsibleForAnyAsset);
	}

	/**
	 * Will find the main supplier {@link AssetSupplierMapping} if none is found a default placeholder will be returned
	 */
	public AssetSupplierMapping findMainSupplier(final Asset asset) {
		if (asset.getSupplier() == null) {
			return AssetSupplierMapping.builder().asset(asset).build();
		}
		return asset.getSuppliers().stream()
				.filter(s -> Objects.equals(s.getSupplier().getId(), asset.getSupplier().getId()))
				.findFirst().orElse(AssetSupplierMapping.builder().asset(asset).build());
	}

	/**
	 * if NextInspection is of type DATE it just returns the inputted value
	 */
	public LocalDate getNextInspectionByInterval(final Asset asset, final LocalDate date) {
		if (asset.getNextInspection() == null) {
			return null;
		}
		return switch (asset.getNextInspection()) {
			case DBS -> null;
			case DATE -> //should never actually hit this case as we check prior.
					date;
			case MONTH -> date.plusMonths(1);
			case QUARTER -> date.plusMonths(3);
			case HALF_YEAR -> date.plusMonths(6);
			case YEAR -> date.plusYears(1);
			case EVERY_2_YEARS -> date.plusYears(2);
			case EVERY_3_YEARS -> date.plusYears(3);
			case EVERY_4_YEARS -> date.plusYears(4);
		};
	}

	@Transactional
	public void deleteById(final Asset asset) {
		relationService.deleteRelatedTo(asset.getId());
		dataProcessingDao.delete(asset.getDataProcessing());
		assetDao.delete(asset);
	}

	private static void addDefaultSubSupplier(final Asset saved) {
		if (saved.getSupplier() != null && saved.getSuppliers().isEmpty()) {
			saved.getSuppliers().add(AssetSupplierMapping.builder()
					.asset(saved)
					.supplier(saved.getSupplier())
					.build());
		}
	}

	public Asset save(final Asset asset) {
		return assetDao.save(asset);
	}

	@Transactional
	public void updateNextRevisionAssociatedTask(final DPIA dpia) {
		findAssociatedCheck(dpia)
				.ifPresent(t -> dpia.setNextRevision(t.getNextDeadline()));
	}

    public Optional<Task> findAssociatedCheck(final DPIA dpia) {
        final List<Task> tasks = taskService.findTaskWithProperty(ASSOCIATED_ASSET_DPIA_PROPERTY, "" + dpia.getId());
        if (tasks == null || tasks.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(tasks.getFirst());
    }

	@Transactional
	public Task createOrUpdateAssociatedCheck(DPIA dpia, User updatedUser) {
		final LocalDate deadline = dpia.getNextRevision();
		if (deadline != null && dpia.getRevisionInterval() != null) {
			final Task task = findAssociatedCheck(dpia).orElseGet(() -> createAssociatedCheck(dpia));
			task.setName(dpiaCheckName(dpia));
			task.setNextDeadline(dpia.getNextRevision());
			task.setResponsibleUsers(updatedUser != null ? Set.of(updatedUser) : Collections.emptySet());
			task.setDescription("Revider DPIA for " + (dpia.getAssets().isEmpty() ? dpia.getName()
					: String.join(", ", dpia.getAssets().stream().map(Relatable::getName).toList())));
			setTaskRevisionInterval(dpia, task);
			return task;
		}
		return null;
	}

	/**
	 * En konsekvensanalyse behøver ikke være knyttet til et aktiv, og falder da tilbage på sit eget navn.
	 */
	private static String dpiaCheckName(final DPIA dpia) {
		final List<Asset> assets = dpia.getAssets();
		if (assets.isEmpty()) {
			return "DPIA for " + dpia.getName();
		}
		return "DPIA for " + assets.getFirst().getName() + (assets.size() > 1 ? " med flere" : "");
	}

	private Task createAssociatedCheck(final DPIA dpia) {
		final Task task = new Task();

		task.setName(dpiaCheckName(dpia));

		task.setCreatedAt(LocalDateTime.now());
		task.getProperties().add(Property.builder()
				.entity(task)
				.key(ASSOCIATED_ASSET_DPIA_PROPERTY)
				.value("" + dpia.getId())
				.build()
		);
		task.setTaskType(TaskType.CHECK);
		task.setResponsibleUsers(dpia.getResponsibleUser() != null ? Set.of(dpia.getResponsibleUser()) : Set.of(userService.currentUser()));
		task.setNextDeadline(dpia.getNextRevision());
		task.setNotifyResponsible(true);
		final Task savedTask = taskService.saveTask(task);
		relationService.addRelation(dpia, task);
		return savedTask;
	}

	private static void setTaskRevisionInterval(final DPIA dpia, final Task task) {
		switch (dpia.getRevisionInterval()) {
			case YEARLY -> task.setRepetition(TaskRepetition.YEARLY);
			case EVERY_SECOND_YEAR -> task.setRepetition(TaskRepetition.EVERY_SECOND_YEAR);
			case EVERY_THIRD_YEAR -> task.setRepetition(TaskRepetition.EVERY_THIRD_YEAR);
			case EVERY_FOURTH_YEAR -> task.setRepetition(TaskRepetition.EVERY_FOURTH_YEAR);
			case NONE -> task.setRepetition(TaskRepetition.NONE);
		}
	}

	public PlaceholderInfo getDPIAResponsePlaceholderInfo(Asset asset) {
		DataProcessing dataProcessing = asset.getDataProcessing();
		final ChoiceList accessWhoChoices = choiceService.findChoiceList("dp-access-who-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find accessWhoIdentifiers Choices"));
		final ChoiceList accessCountChoices = choiceService.findChoiceList("dp-access-count-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find accessWhoIdentifiers Choices"));
		final ChoiceList storageDurationChoices = choiceService.findChoiceList("dp-person-storage-duration-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find storageDurationIdentifiers Choices"));
		final ChoiceList personCategories = choiceService.findChoiceList("dp-person-categories-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find personCategoriesInformationIdentifiers1 Choices"));
		final ChoiceList sensitivePersonCategories = choiceService.findChoiceList("dp-person-categories-sensitive-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find personCategoriesInformationIdentifiers2 Choices"));
		final ChoiceList registeredPersonCategories = choiceService.findChoiceList("dp-categories-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find personCategoriesRegisteredIdentifiers Choices"));
		final String selectedAccessWhoTitles = accessWhoChoices.getValues().stream().filter(c -> dataProcessing.getAccessWhoIdentifiers().contains(c.getIdentifier())).map(ChoiceValue::getCaption).collect(Collectors.joining(", "));
		final String selectedAccessCountTitle = !StringUtils.hasLength(dataProcessing.getAccessCountIdentifier()) ? "" : accessCountChoices.getValues().stream().filter(c -> Objects.equals(dataProcessing.getAccessCountIdentifier(), c.getIdentifier())).findAny().get().getCaption();
		final Set<String> selectedStorageTimeIdentifiers = dataProcessing.getStorageTimeIdentifiers();
		final String howLongTitle = selectedStorageTimeIdentifiers == null ? "" : storageDurationChoices.getValues().stream()
				.filter(c -> selectedStorageTimeIdentifiers.contains(c.getIdentifier()))
				.map(ChoiceValue::getCaption)
				.collect(Collectors.joining(", "));
		final Set<String> personalDataTypesTitles = new HashSet<>();
		final Set<String> categoriesOfRegisteredTitles = new HashSet<>();
		for (DataProcessingCategoriesRegistered registeredCategory : dataProcessing.getRegisteredCategories()) {
			personCategories.getValues().stream().filter(c -> Objects.equals(c.getIdentifier(), registeredCategory.getPersonCategoriesRegisteredIdentifier())).findAny().ifPresent(choiceValue -> categoriesOfRegisteredTitles.add(choiceValue.getCaption()));
			personalDataTypesTitles.addAll(sensitivePersonCategories.getValues().stream().filter(c -> registeredCategory.getPersonCategoriesInformationIdentifiers().contains(c.getIdentifier())).map(ChoiceValue::getCaption).collect(Collectors.toSet()));
			personalDataTypesTitles.addAll(registeredPersonCategories.getValues().stream().filter(c -> registeredCategory.getPersonCategoriesInformationIdentifiers().contains(c.getIdentifier())).map(ChoiceValue::getCaption).collect(Collectors.toSet()));
		}
		return new PlaceholderInfo(dataProcessing.getTypesOfPersonalInformationFreetext() == null ? "" : dataProcessing.getTypesOfPersonalInformationFreetext(), selectedAccessWhoTitles, selectedAccessCountTitle, howLongTitle, personalDataTypesTitles, categoriesOfRegisteredTitles);
	}

	public boolean isInUseOnAssets(Long choiceValueId) {
		return assetDao.countByAssetType_Id(choiceValueId) > 0
				|| assetDao.existsBySupervisoryModelId(choiceValueId)
				|| assetDao.existsByAssetCategoryId(choiceValueId);
	}

	@Override
	@Transactional
	public Tag addTag(Long entityId, Tag tag) {
		Asset entity = assetDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Asset.class.getSimpleName() + " not found with id: " + entityId));

		entity.getTags().add(tag);
		assetDao.save(entity);

		return tag;
	}

	@Override
	@Transactional
	public Tag removeTag(Long entityId, Long tagId) {
		Asset entity = assetDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Asset.class.getSimpleName() + " not found with id: " + entityId));

		Set<Tag> tags = entity.getTags();
		Tag tag = tags.stream().filter(t -> t.getId() == tagId).findAny().orElse(null);
		if (tag != null) {
			entity.getTags().remove(tag);
			assetDao.save(entity);
		}
		return tag;
	}

	@Override
	public Set<Tag> findTagsByEntityId(Long entityId) {
		return assetDao.findTagsByEntityId(entityId);
	}

	@Override
	public Set<Tag> findTagsByEntityIds(Collection<Long> entityIds) {
		return assetDao.findTagsByEntityIds(entityIds);
	}

	@Override
	public Class<Asset> getEntityType() {
		return Asset.class;
	}

	record DPIAQuestionDTO(String question, String templateAnswer, String response) {
	}

	record DPIASectionDTO(String sectionIdentifier, String heading, String explainer, List<DPIAQuestionDTO> questions) {
	}

	record DPIAThreatAssessmentDTO(long threatAssessmentId, String threatAssessmentName, String date, boolean signed, RiskAssessment status) {
	}

	public byte[] getDPIAPdf(DPIA dpia) throws IOException {
		String html = getDPIAHTML(dpia);
		return convertHtmlToPdf(html);
	}

	public ByteArrayOutputStream getDPIADocx(DPIA dpia) throws IOException {
		String html = getDPIAHTML(dpia);
		return htmlToDocxExporterService.convert(html);
	}

	public byte[] getDPIAScreeningPdf(DPIA dpia) throws IOException {
		String html = getDPIAScreeningHTML(dpia);
		return convertHtmlToPdf(html);
	}

	private String getDPIAHTML(DPIA dpia) {
		final List<Asset> assets = dpia.getAssets();
		final List<Relatable> allRelatedTo = assets.stream().flatMap(a -> relationService.findAllRelatedTo(a).stream()).toList();
		final List<ThreatAssessment> threatAssessments = allRelatedTo.stream()
				.filter(r -> r.getRelationType() == RelationType.THREAT_ASSESSMENT)
				.map(ThreatAssessment.class::cast)
				.sorted(Comparator.comparing(Relatable::getCreatedAt)
						.reversed())
				.collect(Collectors.toList());

		var context = new Context();

		List<DPIASectionDTO> sections = buildDPIASections(dpia);
		context.setVariable("dpiaSections", sections);
		context.setVariable("dpiaThreatAssesments", buildDPIAThreatAssessments(dpia, threatAssessments));
		context.setVariable("conclusion", sanitizeHtmlFragment(dpia.getConclusion()));
		final String assetNames = String.join(", ", assets.stream().map(Asset::getName).toList());
		context.setVariable("assetNames", assetNames);
		// uden aktiv er der intet system at henvise til, og rapporten bruger konsekvensanalysens eget navn
		context.setVariable("reportTitle", assets.isEmpty() ? dpia.getName() : "Konsekvensanalyse vedr. " + assetNames);
		context.setVariable("assetTypeNames", String.join(", ", dpia.getAssets().stream().map(a -> a.getAssetType().getCaption()).toList()));
		context.setVariable("responsibleUserNames", String.join(", ", assets.stream().flatMap(a -> a.getResponsibleUsers().stream().map(u -> u.getName() + " (" + u.getUserId() + ")")).toList()));
		context.setVariable("managerNames", String.join(", ", assets.stream().flatMap(a -> a.getManagers().stream().map(u -> u.getName() + " (" + u.getUserId() + ")")).toList()));
		context.setVariable("supplierName", String.join(", ", assets.stream().filter(a -> a.getSupplier() != null).map(a -> a.getSupplier().getName()).filter(n -> n != null && n.isBlank()).toList()));

		return templateEngine.process("reports/dpia/dpia_pdf", context);
	}

	public record ScreeningQuestionDTO(String question, String answer, boolean dangerous) {
	}

	public record ScreeningCategoryDTO(String title, long dangerousValueCount, List<ScreeningQuestionDTO> questions) {
	}

	public record ScreeningDTO(Long dpiaId, List<ScreeningCategoryDTO> categories, String recommendation, EstimationDTO recommendedEstimation) {
	}

	private String getDPIAScreeningHTML(DPIA dpia) {
		List<String> dangerousValues = listOf("dpia-yes", "dpia-partially", "dpia-dont-know");
		List<String> alwaysRed = listOf("dpia-7");

		final List<DataProtectionImpactScreeningAnswer> assetDPIADTOs = new ArrayList<>();
		final List<ChoiceDPIA> choiceDPIA = choiceDPIADao.findAll();
		for (final ChoiceDPIA choice : choiceDPIA) {
			final DataProtectionImpactScreeningAnswer defaultAnswer = new DataProtectionImpactScreeningAnswer();
			defaultAnswer.setAssessment(dpia.getDpiaScreening());
			defaultAnswer.setChoice(choice);
			defaultAnswer.setAnswer(null);
			defaultAnswer.setId(0);
			final DataProtectionImpactScreeningAnswer dpiaAnswer = dpia.getDpiaScreening().getDpiaScreeningAnswers().stream()
					.filter(m -> Objects.equals(m.getChoice().getId(), choice.getId()))
					.findAny().orElse(defaultAnswer);
			assetDPIADTOs.add(dpiaAnswer);
		}

		var context = new Context();
		context.setVariable("questions", assetDPIADTOs);

		Map<String, List<DataProtectionImpactScreeningAnswer>> categories = assetDPIADTOs.stream().collect(groupingBy(dto -> dto.getChoice().getCategory(), toList()));

		boolean alwaysRedPresent = false;

		Map<String, List<ScreeningQuestionDTO>> questionDtos = new HashMap<>();
		for (var entrySet : categories.entrySet()) {
			if (entrySet.getValue().stream().anyMatch(answ -> alwaysRed.contains(answ.getChoice().getIdentifier()))) {
				alwaysRedPresent = true;
			}
			questionDtos.put(entrySet.getKey(), entrySet.getValue().stream().map(answer -> {
				Optional<ChoiceValue> answerChoice = answer.getChoice().getValues().stream().filter(val -> val.getIdentifier().equalsIgnoreCase(answer.getAnswer())).findAny();
				return new ScreeningQuestionDTO(
						answer.getChoice().getName(),
						answerChoice.isPresent() ? answerChoice.get().getCaption() : "",
						alwaysRed.contains(answer.getAnswer())
								|| dangerousValues.contains(answer.getAnswer()));
			}).toList());
		}

		List<ScreeningCategoryDTO> categoryDtos = questionDtos.entrySet().stream().map(entrySet -> new ScreeningCategoryDTO(
				entrySet.getKey(),
				entrySet.getValue().stream().filter(question -> question.dangerous).count(),
				entrySet.getValue()
		)).toList();

		Map<String, Integer> orderMapping = new HashMap<>();
		orderMapping.put("Personoplysninger", 0);
		orderMapping.put("Behandling", 1);
		orderMapping.put("Nye teknologier", 2);
		List<ScreeningCategoryDTO> categoryDtosSorted = new ArrayList<>(categoryDtos);
		categoryDtosSorted.sort(Comparator.comparingInt(a -> orderMapping.get(a.title) != null ? orderMapping.get(a.title) : 999));

		String recommendation = "Du skal ikke udføre konsekvensanalyse da behandlingen sandsynligvis ikke indebærer risiko for de registrerede";
		EstimationDTO recommendedEstimation = EstimationDTO.BLANK;
		if (alwaysRedPresent || categoryDtosSorted.stream().anyMatch(cat -> cat.dangerousValueCount > 1)) {
			recommendation = "Du skal udføre konsekvensanalyse da behandlingen sandsynligvis indebærer en høj risiko for de registrerede (se røde bekymringer)";
			recommendedEstimation = EstimationDTO.DANGER;
		}
		else if (categoryDtosSorted.stream().anyMatch(cat -> cat.dangerousValueCount > 0)) {
			recommendation = "Du skal ikke udføre konsekvensanalyse da behandlingen sandsynligvis indebærer risiko for de registrerede, men ikke en høj risiko (se gule bekymringer)";
			recommendedEstimation = EstimationDTO.WARNING;
		}

		ScreeningDTO screeningDTO = new ScreeningDTO(
				dpia.getId(),
				categoryDtosSorted,
				recommendation,
				recommendedEstimation
		);

		context.setVariable("screening", screeningDTO);
		return templateEngine.process("reports/dpia/screening_pdf", context);
	}

	private List<DPIASectionDTO> buildDPIASections(DPIA dpia) {
		List<DPIASectionDTO> sections = new ArrayList<>();
		List<DPIATemplateSection> allSections = dpiaTemplateSectionService.findAll().stream()
				.sorted(Comparator.comparing(DPIATemplateSection::getSortKey))
				.toList();

		for (DPIATemplateSection templateSection : allSections) {
			if (templateSection.isHasOptedOut()) {
				continue;
			}

			List<DPIAQuestionDTO> questionDTOS = new ArrayList<>();
			DPIAResponseSection matchSection = dpia.getDpiaResponseSections().stream().filter(s -> s.getDpiaTemplateSection().getId() == templateSection.getId()).findAny().orElse(null);

			if (matchSection != null && !matchSection.isSelected()) {
				continue;
			}

			List<DPIATemplateQuestion> questions = templateSection.getDpiaTemplateQuestions().stream()
					.filter(q -> !q.isDeleted())
					.sorted(Comparator.comparing(DPIATemplateQuestion::getSortKey))
					.toList();

			// a section where every question has been deleted from the template has nothing to report,
			// except the scope section which also renders rows that do not come from the template
			if (questions.isEmpty() && !Constants.DPIA_SCOPE_SECTION_IDENTIFIER.equals(templateSection.getIdentifier())) {
				continue;
			}

			for (DPIATemplateQuestion templateQuestion : questions) {

				DPIAResponseSectionAnswer matchAnswer = matchSection == null ? null : matchSection.getDpiaResponseSectionAnswers().stream().filter(s -> s.getDpiaTemplateQuestion().getId() == templateQuestion.getId()).findAny().orElse(null);

				String templateAnswer = templateQuestion.getAnswerTemplate() == null ? "" : templateQuestion.getAnswerTemplate();
				if (matchAnswer == null) {
					questionDTOS.add(new DPIAQuestionDTO(templateQuestion.getQuestion(), templateAnswer, ""));
				}
				else {
					String imgParsedResponse = handleResponseImg(matchAnswer.getResponse());
					questionDTOS.add(new DPIAQuestionDTO(templateQuestion.getQuestion(), templateAnswer, imgParsedResponse));
				}
			}

			sections.add(new DPIASectionDTO(templateSection.getIdentifier(), templateSection.getHeading(), sanitizeHtmlFragment(templateSection.getExplainer()), questionDTOS));

		}
		return sections;
	}

	private List<DPIAThreatAssessmentDTO> buildDPIAThreatAssessments(DPIA dpia, List<ThreatAssessment> threatAssessments) {
		List<DPIAThreatAssessmentDTO> result = new ArrayList<>();
		Set<String> selectedThreatAssessments = dpia.getCheckedThreatAssessmentIds() == null ? new HashSet<>() : Arrays.stream(dpia.getCheckedThreatAssessmentIds().split(",")).collect(Collectors.toSet());
		for (ThreatAssessment threatAssessment : threatAssessments) {
			boolean selected = selectedThreatAssessments.contains(threatAssessment.getId().toString());
			if (selected) {
				String date = threatAssessment.getCreatedAt().format(Constants.DK_DATE_FORMATTER);
				DPIAThreatAssessmentDTO dto = new DPIAThreatAssessmentDTO(threatAssessment.getId(), threatAssessment.getName(), date, threatAssessment.getThreatAssessmentReportApprovalStatus().equals(ThreatAssessmentReportApprovalStatus.SIGNED), threatAssessment.getAssessment());
				result.add(dto);
			}
		}
		return result;
	}

	private byte[] convertHtmlToPdf(String html) throws IOException {
		var outputStream = new ByteArrayOutputStream();
		var renderer = new ITextRenderer();
		renderer.setDocumentFromString(html);
		renderer.layout();
		renderer.createPDF(outputStream);
		var result = outputStream.toByteArray();
		outputStream.close();
		return result;
	}

	private String sanitizeHtmlFragment(String html) {
		if (html == null || html.isBlank()) {
			return html;
		}
		Document doc = Jsoup.parseBodyFragment(html);
		doc.outputSettings()
			.syntax(Document.OutputSettings.Syntax.xml)
			.escapeMode(Entities.EscapeMode.xhtml)
			.charset(StandardCharsets.UTF_8);
		return doc.body().html();
	}

	private String handleResponseImg(String response) {
		Document doc = Jsoup.parse(response);
		Elements imgTags = doc.select("img[src]");

		for (Element img : imgTags) {
			String dataUri = uploadedImageAsDataUri(img.attr("src"));
			if (dataUri == null) {
				img.remove();
				continue;
			}
			img.attr("src", dataUri);
			setImgResizedStyle(img);
		}

		doc.outputSettings().syntax(Document.OutputSettings.Syntax.xml);
		doc.outputSettings().escapeMode(Entities.EscapeMode.xhtml);
		doc.outputSettings().charset(StandardCharsets.UTF_8);

		return doc.body().html();
	}

	// Only images uploaded through the editor are embedded; the report never fetches a URL from the answer.
	private String uploadedImageAsDataUri(String src) {
		int keyIndex = src.indexOf("key=");
		if (keyIndex < 0) {
			return null;
		}

		try {
			byte[] bytes = s3Service.downloadBytes(src.substring(keyIndex + "key=".length()));
			String mimeType = bytes == null ? null : imageMimeType(bytes);
			return mimeType == null ? null : "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);
		}
		catch (IOException e) {
			log.warn("Could not embed image in DPIA report: {}", src);
			return null;
		}
	}

	private static String imageMimeType(byte[] bytes) throws IOException {
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			return readers.hasNext() ? readers.next().getOriginatingProvider().getMIMETypes()[0] : null;
		}
	}

	/**
	 * Dirty hack because aspect ratio is to new to be supported by flying saucer
	 *
	 * @param img
	 * @return
	 */
	private Element setImgResizedStyle(Element img) {
		String style = img.attr("style");
		if (style.isBlank()) {
			return img;
		}
		Float aspectRatioA = null;
		Float aspectRatioB = null;
		Float widthPercent = null;

		Map<String, String> newProperties = new HashMap<>();
		String[] properties = style.split(";");
		for (String property : properties) {
			String[] keyValuePair = property.split(":");
			String key = keyValuePair[0];
			String value = keyValuePair[1];
			newProperties.put(key, value);
		}

		if (!newProperties.containsKey("aspect-ratio") || !newProperties.containsKey("width")) {
			return img;
		}
		String[] aspectRatioSet = newProperties.get("aspect-ratio").split("/");
		try {
			aspectRatioA = (aspectRatioSet[0] == null || aspectRatioSet[0].trim().isEmpty()) ? null : Float.parseFloat(aspectRatioSet[0].trim());

			aspectRatioB = (aspectRatioSet[1] == null || aspectRatioSet[1].trim().isEmpty()) ? null : Float.parseFloat(aspectRatioSet[1].trim());

			String widthPercentString = newProperties.get("width");
			widthPercent = widthPercentString.replace("%", "").trim().isEmpty() ? null : Float.parseFloat(widthPercentString.replace("%", "").trim());
		}
		catch (NumberFormatException e) {
			return img;
		}

		if (widthPercent != null && aspectRatioA != null && aspectRatioB != null) {
			Float ratio = aspectRatioA / aspectRatioB;
			Float heightPercent = widthPercent * ratio;
			newProperties.put("height", heightPercent + "%");
		}

		StringBuilder builder = new StringBuilder();
		for (Map.Entry<String, String> entry : newProperties.entrySet()) {
			builder
					.append(entry.getKey())
					.append(":")
					.append(entry.getValue())
					.append(";");
		}

		img.attr("style", builder.toString());
		return img;
	}

	public boolean isSystemOwnerAnywhere(String userUuid) {
		return assetDao.existsByResponsibleUsers_UuidContains(userUuid);
	}

	public Set<Asset> getAllForSystemOwner(String userUuid) {
		return assetDao.findByResponsibleUsers_Uuid(userUuid);
	}

	// Helper method to get DBSAssets and avoid duplicated code in export and list
	@Transactional
	public Page<DBSAssetGrid> getDbsAssets(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		Page<DBSAssetGrid> assets;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			assets = dbsAssetGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, DBSAssetGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					DBSAssetGrid.class
			);
		}
		else {
			assets = dbsAssetGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, DBSAssetGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					DBSAssetGrid.class
			);
		}
		return assets;
	}

	// Helper method to get assets and avoid duplicated code in export and list
	public Page<AssetGrid> getAssets(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		Page<AssetGrid> assets;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			assets = assetGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, AssetGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					AssetGrid.class
			);
		}
		else {
			assets = assetGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, AssetGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					AssetGrid.class
			);
		}
		return assets;
	}

	public List<Asset> getByIds(List<Long> ids) {
		return assetDao.findAllById(ids);
	}

	public Long countBySupplierId(Long supplierId) {
		return assetDao.countBySupplierId(supplierId);
	}

	public List<Asset> getAllForContactsReport(String userUuid) {
		List<Asset> assets;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			assets = assetDao.findAllByAssetType_Identifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID);
		}
		else {
			assets = new ArrayList<>(assetDao.findByAssetType_IdentifierAndResponsibleUsers_Uuid(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID, userUuid));
		}
		return assets;
	}

	@Transactional
	public List<DBSAssetGrid> findDBSGridByIds(List<Long> ids) {
		if (ids == null || ids.isEmpty() || !SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return List.of();
		}

		return dbsAssetGridDao.findAllById(ids);
	}

	public List<AssetGrid> findByIds(List<Long> ids, User user) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		// Fetch all asset grids by IDs
		List<AssetGrid> assetGrids = assetGridDao.findAllById(ids);

		// Apply security filtering
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return assetGrids;
		} else {
			// User can only read assets they are responsible for
			return assetGrids.stream()
					.filter(ag ->
							ag.getResponsibleUserUuids().contains(user.getUuid()) ||
									ag.getManagerUuids().contains(user.getUuid())
					)
					.toList();
		}
	}

	public Map<Long, RiskAssessment> getLatestRiskAssessment(List<Relatable> relatedAssets) {
		if (relatedAssets == null || relatedAssets.isEmpty()) {
			return Map.of();
		}

		final List<Long> assetIds = relatedAssets.stream().map(Relatable::getId).toList();
		final List<Relation> relations = relationService.findRelatedToWithType(assetIds, RelationType.THREAT_ASSESSMENT);
		if (relations == null || relations.isEmpty()) {
			return Map.of();
		}

		final Set<Long> threatAssessmentIds = relations.stream()
				.map(r -> r.getRelationAType() == RelationType.THREAT_ASSESSMENT ? r.getRelationAId() : r.getRelationBId())
				.collect(Collectors.toSet());
		final Map<Long, ThreatAssessment> threatAssessmentsById = threatAssessmentDao.findAllById(threatAssessmentIds).stream()
				.collect(Collectors.toMap(ThreatAssessment::getId, ta -> ta));

		final Map<Long, List<Relation>> relationsByAssetId = relations.stream()
				.collect(groupingBy(r -> r.getRelationAType() == RelationType.THREAT_ASSESSMENT ? r.getRelationBId() : r.getRelationAId()));

		final Map<Long, RiskAssessment> result = new HashMap<>();
		relationsByAssetId.forEach((assetId, rels) -> rels.stream()
				.map(r -> r.getRelationAType() == RelationType.THREAT_ASSESSMENT ? r.getRelationAId() : r.getRelationBId())
				.map(threatAssessmentsById::get)
				.filter(Objects::nonNull)
				.filter(ta -> ta.getAssessment() != null)
				.max(Comparator.comparing(Relatable::getCreatedAt))
				.ifPresent(ta -> result.put(assetId, ta.getAssessment())));
		return result;
	}

	/** Loads the TIA of an editable asset, or throws the appropriate HTTP status. */
	public TransferImpactAssessment getEditableTia(final Long assetId) {
		final Asset asset = findById(assetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!isEditable(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		final TransferImpactAssessment tia = asset.getTia();
		if (tia == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		return tia;
	}

	/** Content edits are only allowed while the TIA is NOT accepted. */
	public void updateTiaContent(TransferImpactAssessment existingTia, TransferImpactAssessment newTia) {
		if (existingTia.isAccepted()) {
			// Server-side enforcement of the "locked when accepted" invariant.
			throw new ResponseStatusException(HttpStatus.CONFLICT, "TIA is accepted and locked for editing");
		}

		existingTia.setForwardInformationToOtherSuppliers(newTia.getForwardInformationToOtherSuppliers());
		if (existingTia.getForwardInformationToOtherSuppliers() != ForwardInformationToOtherSuppliers.YES) {
			existingTia.setForwardInformationToOtherSuppliersDetail(null);
		} else {
			existingTia.setForwardInformationToOtherSuppliersDetail(newTia.getForwardInformationToOtherSuppliersDetail());
		}

		existingTia.setAccessType(newTia.getAccessType());
		existingTia.setAssessment(newTia.getAssessment());
		existingTia.setConclusion(newTia.getConclusion());
		existingTia.setLink(newTia.getLink());
		existingTia.setExpectedTransferDuration(newTia.getExpectedTransferDuration());
		existingTia.setContractualSecurityMeasures(newTia.getContractualSecurityMeasures());
		existingTia.setTechnicalSecurityMeasures(newTia.getTechnicalSecurityMeasures());
		existingTia.setOrganizationalSecurityMeasures(newTia.getOrganizationalSecurityMeasures());
		existingTia.setRegisteredCategories(newTia.getRegisteredCategories());
		existingTia.setInformationTypes(newTia.getInformationTypes());
		existingTia.setTransferCaseDescription(newTia.getTransferCaseDescription());
	}

	public void acceptTia(final TransferImpactAssessment tia, final String comment) {
		final User user = userService.findByUuid(SecurityUtil.getLoggedInUserUuid())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Logged in user not found"));
		acceptTia(tia, user, comment);
	}

	public void acceptTia(final TransferImpactAssessment tia, final User user, final String comment) {
		if (tia.isAccepted()) {
			return; // idempotent - acceptance metadata is fixed once set
		}
		tia.setAccepted(true);
		tia.setAcceptedDate(LocalDate.now());
		tia.setAcceptedByUuid(user.getUuid());
		tia.setAcceptedByName(user.getName());
		tia.setAcceptedComment(comment);
	}

	public void removeTiaAcceptance(TransferImpactAssessment tia) {
		tia.setAccepted(false);
		tia.setAcceptedDate(null);
		tia.setAcceptedByUuid(null);
		tia.setAcceptedByName(null);
		tia.setAcceptedComment(null);
	}

	public void setDepartments(final List<OrganisationUnitEO> departmentsEO, final Asset asset) {
		final List<OrganisationUnit> departments = departmentsEO.stream()
				.map(d -> organisationService.findByUuid(d.getUuid())
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department not found")))
				// After the lookup, as the uuid column ignores case
				.distinct()
				.toList();
		asset.setDepartments(departments);
	}

	public void setAssetType(final AssetTypeUpdateEO assetTypeEO, final Asset asset) {
		final ChoiceList assetTypeChoiceList = choiceService.findChoiceList("asset-type")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No asset types found"));
		final ChoiceValue assetType = assetTypeChoiceList.getValues().stream()
				.filter(value -> value.getIdentifier().equals(assetTypeEO.getIdentifier()))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "AssetType identifier is not valid"));
		asset.setAssetType(assetType);
	}

	/**
	 * The original categories are found by their API name (GREEN, YELLOW, WHITE, RED) also when they have been
	 * renamed. Any other value is looked up by its name in the choice list. No value clears the category.
	 */
	public void setAssetCategory(final String category, final Asset asset) {
		if (!StringUtils.hasText(category)) {
			asset.setAssetCategory(null);
			return;
		}

		final Optional<String> standardIdentifier = StandardAssetCategory.fromApiName(category)
				.map(StandardAssetCategory::getIdentifier);
		final ChoiceValue value = choiceService.getAssetCategoryChoiceList().getValues().stream()
				.filter(candidate -> standardIdentifier
						.map(identifier -> identifier.equals(candidate.getIdentifier()))
						.orElseGet(() -> candidate.getCaption().equalsIgnoreCase(category.trim())))
				.findFirst()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "AssetCategory is not valid"));
		asset.setAssetCategory(value);
	}

	/**
	 * A submitted form can carry the id of any choice value, so it has to belong to the category list.
	 */
	public ChoiceValue validAssetCategory(final ChoiceValue submitted) {
		if (submitted == null) {
			return null;
		}
		return choiceService.findValueInList(choiceService.getAssetCategoryChoiceList(), submitted.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kategorien findes ikke"));
	}
}
