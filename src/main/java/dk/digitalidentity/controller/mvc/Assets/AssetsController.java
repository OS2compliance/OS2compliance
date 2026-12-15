package dk.digitalidentity.controller.mvc.Assets;

import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import com.fasterxml.jackson.core.JsonProcessingException;
import dk.digitalidentity.Constants;
import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.dao.AssetMeasuresDao;
import dk.digitalidentity.dao.ChoiceMeasuresDao;
import dk.digitalidentity.dao.DBSAssetDao;
import dk.digitalidentity.event.AssetRiskKitosEvent;
import dk.digitalidentity.event.AssetUpdatedEvent;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.mapping.AiAssessmentMapper;
import dk.digitalidentity.mapping.AssetMapper;
import dk.digitalidentity.model.dto.AssetDPIAPageDTO;
import dk.digitalidentity.model.dto.DataProcessingDTO;
import dk.digitalidentity.model.dto.DataProcessingOversightDTO;
import dk.digitalidentity.model.dto.SaveMeasureDTO;
import dk.digitalidentity.model.dto.SaveMeasuresDTO;
import dk.digitalidentity.model.dto.ViewMeasureDTO;
import dk.digitalidentity.model.dto.ViewMeasuresDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetMeasure;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.AssetProductLink;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceMeasure;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIAReport;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.TransferImpactAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ColorStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DPIAScreeningConclusion;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.RiskAssessment;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.ThirdCountryTransfer;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireAsset;
import dk.digitalidentity.service.AiAssessmentService;
import dk.digitalidentity.service.AssetFieldOwnershipService;
import dk.digitalidentity.service.AssetFieldOwnershipService.Client;
import dk.digitalidentity.service.AssetFieldOwnershipService.Kitos;
import dk.digitalidentity.service.AssetOversightService;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.AssetSupplierMappingService;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.ChoiceValueService;
import dk.digitalidentity.service.DPIATemplateQuestionService;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.DPIATemplateSectionService;
import dk.digitalidentity.service.DPIATemplateService;
import dk.digitalidentity.service.DPIATemplateService;
import dk.digitalidentity.service.DataProcessingService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.ScaleService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import dk.digitalidentity.simple_queue.QueueMessage;
import dk.digitalidentity.simple_queue.json.JsonSimpleMessage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.integration.kitos.KitosConstants.*;

@SuppressWarnings("ClassEscapesDefinedScope")
@Slf4j
@Controller
@RequireAsset
@RequestMapping("assets")
@RequiredArgsConstructor
public class AssetsController {
	private final RelationService relationService;
    private final ChoiceService choiceService;
	private final SupplierService supplierService;
	private final AssetMeasuresDao assetMeasuresDao;
	private final ChoiceMeasuresDao choiceMeasuresDao;
    private final DataProcessingService dataProcessingService;
    private final ScaleService scaleService;
    private final ThreatAssessmentService threatAssessmentService;
    private final AssetOversightService assetOversightService;
    private final AssetService assetService;
    private final AssetFieldOwnershipService assetFieldOwnershipService;
	private final SettingsService settingsService;
    private final TaskService taskService;
    private final DPIATemplateSectionService dpiaTemplateSectionService;
    private final DPIATemplateQuestionService dpiaTemplateQuestionService;
	private final AssetMapper assetMapper;
	private final ApplicationEventPublisher eventPublisher;
	private final OS2complianceConfiguration os2complianceConfiguration;
	private final ChoiceValueService choiceValueService;
	private final AssetSupplierMappingService assetSupplierMappingService;
	private final DBSAssetDao dBSAssetDao;
	private final AiAssessmentService aiAssessmentService;
	private final AiAssessmentMapper aiAssessmentMapper;
	private final DPIATemplateService dpiaTemplateService;
	private final CatalogService catalogService;

	private static final List<DateTimeFormatter> DATE_TIME_FORMATTERS = List.of(DateTimeFormatter.ofPattern("dd/MM-yyyy"), DateTimeFormatter.ofPattern("d/MM-yyyy"), DateTimeFormatter.ofPattern("dd/M-yyyy"), DateTimeFormatter.ofPattern("d/M-yyyy"));

	@RequireReadOwnerOnly
	@GetMapping
	public String assetsList(final Model model) {
		model.addAttribute("assetCategories", choiceService.getAssetCategories());
		return "assets/index";
	}

	@RequireReadOwnerOnly
	@GetMapping("link-row")
	public String linkRow() {
		return "fragments/linkRow :: linkRow(link=null, index=0, prefix='productLinks')";
	}

	@RequireUpdateOwnerOnly
	@GetMapping("form")
	public String form(final Model model, @RequestParam(name = "id", required = false) final Long id) {
		if (id == null) {
			// creating requires create-all, editing is checked against the asset below
			if (!SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			model.addAttribute("asset", new Asset());
			model.addAttribute("formId", "createForm");
			model.addAttribute("formTitle", "Nyt aktiv");
            model.addAttribute("editMode", false);
			model.addAttribute("fieldMarks", Map.of());
			model.addAttribute("lockedFields", List.of());
		} else {
			final Asset asset = assetService.get(id)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			ensureEditingIsAllowed(asset);
			model.addAttribute("asset", asset);
			model.addAttribute("formId", "editForm");
			model.addAttribute("formTitle", "Rediger aktiv");
            model.addAttribute("editMode", true);
			addFieldMarks(model, asset);
		}
        model.addAttribute("allAssetTypes", choiceService.getAssetTypeChoiceList().getValues());
		return "assets/form";
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("form")
	public String formCreate(@ModelAttribute final Asset asset) {

        //Determine if creating or editing
        if (asset.getId() != null) {
            Asset existingAsset = assetService.findById(asset.getId())
                .orElseThrow();
			ensureEditingIsAllowed(existingAsset);
			// Those maintained by another system are locked in the form, so they are not submitted
			final Set<OwnableAssetField> locked = assetFieldOwnershipService.locked(existingAsset).keySet();
			if (!locked.contains(OwnableAssetField.NAME)) {
				existingAsset.setName(asset.getName());
			}
			if (!locked.contains(OwnableAssetField.ASSET_TYPE)) {
				existingAsset.setAssetType(asset.getAssetType());
			}

            assetService.save(existingAsset);

            return "redirect:/assets";
		} else {
			if (!SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			asset.setAssetStatus(AssetStatus.NOT_STARTED);
			asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
			asset.setCriticality(Criticality.NON_CRITICAL);
			asset.setActive(true);
            final Asset newAsset = assetService.create(asset);
            return "redirect:/assets/" + newAsset.getId();
        }
	}

	/** kitos: shown with the OS2kitos logo, in grayscale once the link to OS2kitos is removed. */
	public record FieldMark(String owner, boolean kitos, boolean grayscale, boolean locked, String icon) {
	}

	private void addFieldMarks(final Model model, final Asset asset) {
		final Map<String, FieldMark> marks = fieldMarks(asset);
		model.addAttribute("fieldMarks", marks);
		model.addAttribute("lockedFields", marks.entrySet().stream().filter(entry -> entry.getValue().locked()).map(Map.Entry::getKey).toList());
	}

	private Map<String, FieldMark> fieldMarks(final Asset asset) {
		final Map<String, FieldMark> marks = new HashMap<>();
		// As before, OS2kitos marks these though they can be changed
		if (assetService.isKitosLinked(asset)) {
			final FieldMark kitos = new FieldMark("OS2kitos", true, assetService.isOldKitos(asset), false, null);
			marks.put(OwnableAssetField.ACTIVE.key(), kitos);
			marks.put(OwnableAssetField.ARCHIVE.key(), kitos);
		}
		assetFieldOwnershipService.locked(asset).forEach((field, owner) -> marks.put(field.key(),
				new FieldMark(owner.name(), owner instanceof Kitos, owner instanceof Kitos kitos && kitos.unlinked(), true,
						owner instanceof Client client ? client.icon() : null)));
		return marks;
	}

	private void ensureEditingIsAllowed(final Asset asset) {
		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
	}

	// the riskAssessmentConductedDate has to be of type Date because LocalDate can not be parsed by JsonSimpleMessage
	record RiskAssessmentKitosSync(long assetId, String fillOption, boolean riskAssessmentConducted, @DateTimeFormat(pattern = "dd/MM-yyyy") Date riskAssessmentConductedDate, String result) {}
    record AssetEditDPIADTO(Long assetId, boolean optOut) {}
	public record AssetRelatedDPIADTO(long id, String name, String responsibleUserName, String responsibleOuName, LocalDate userUpdatedDate, DPIAScreeningConclusion screeningConclusion) {}
	record MeasureChoiceInfo(String identifier) {}
	record MeasureForJs(String identifier, MeasureChoiceInfo choice) {}
	@RequireReadOwnerOnly
	@GetMapping("{id}")
    @Transactional
	public String view(final Model model, @PathVariable final long id) {
		final Asset asset = assetService.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		// Users without read-all may only open the assets they are responsible for (same rule as the list)
		if (!SecurityUtil.isOperationAllowed(Roles.READ_ALL) && !assetService.isOwning(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        final List<Relatable> allRelatedTo = relationService.findAllRelatedTo(asset);
        final List<Relatable> relatedAssets = allRelatedTo.stream().filter(r -> r.getRelationType() == RelationType.ASSET).toList();
		final List<Relatable> registers = allRelatedTo.stream().filter(r -> r.getRelationType() == RelationType.REGISTER).toList();
		final List<Relatable> documents = allRelatedTo.stream().filter(r -> r.getRelationType() == RelationType.DOCUMENT).toList();
		final List<Relatable> precautions = allRelatedTo.stream().filter(r -> r.getRelationType() == RelationType.PRECAUTION).toList();
		final List<Relatable> relatedIncidents = allRelatedTo.stream().filter(r -> r.getRelationType() == RelationType.INCIDENT).toList();
		final List<ThreatAssessment> threatAssessments = allRelatedTo.stream()
            .filter(r -> r.getRelationType() == RelationType.THREAT_ASSESSMENT)
            .map(ThreatAssessment.class::cast)
            .collect(Collectors.toList());
        threatAssessments.sort(Comparator.comparing(Relatable::getCreatedAt).reversed());
		final List<Relatable> relatedTasks = relationService.findAllRelatedTo(asset);

		final ChoiceList acceptListIdentifiers = choiceService.findChoiceList("dp-supplier-accept-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find acceptListIdentifiers Choices"));

//        final ChoiceList dpiaQualityCheckList = choiceService.findChoiceList("dpia-quality-checklist")
//            .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find dpia quality checklist"));

		// MEASURES

		final List<ChoiceMeasure> choiceMeasures = choiceMeasuresDao.findAllSorted();
		final List<AssetMeasure> assetMeasures = assetMeasuresDao.findByAsset(asset);

		final List<ViewMeasureDTO> measures = new ArrayList<>();

		// Create a simplified list for JavaScript (no circular references)
		final List<MeasureForJs> measuresForJs = new ArrayList<>();

		for (final ChoiceMeasure choiceMeasure : choiceMeasures) {
			final AssetMeasure assetMeasure = assetMeasures.stream()
					.filter(m -> m.getMeasure() != null && Objects.equals(m.getMeasure().getId(), choiceMeasure.getId()))
					.findAny().orElse(new AssetMeasure());
			final ViewMeasureDTO measure = new ViewMeasureDTO();

			measure.setId(assetMeasure.getId());
			measure.setAnswer(assetMeasure.getAnswer());
			measure.setNote(assetMeasure.getNote());
			measure.setTask(assetMeasure.getTask());
			measure.setIdentifier(choiceMeasure.getIdentifier());
			measure.setChoice(choiceMeasure);

			measures.add(measure);

			// Add simplified version for JavaScript
			measuresForJs.add(new MeasureForJs(
					choiceMeasure.getIdentifier(),
					new MeasureChoiceInfo(choiceMeasure.getIdentifier())
			));
		}

		final ViewMeasuresDTO measuresForm = new ViewMeasuresDTO(0L, measures);

		// DPIA
//		final List<DataProtectionImpactScreeningAnswerDTO> assetDPIADTOs = new ArrayList<>();

        final AssetEditDPIADTO dpiaForm = new AssetEditDPIADTO(
            asset.getId(),
            asset.isDpiaOptOut()
        );

		List<AssetRelatedDPIADTO> relatedDPIADTOs = asset.getDpias().stream().map(dpia -> new AssetRelatedDPIADTO(
				dpia.getId(),
				dpia.getName(),
				dpia.getResponsibleUser() != null ? (dpia.getResponsibleUser().getName() + " (" + dpia.getResponsibleUser().getUserId()+")") : "",
				dpia.getResponsibleOu() != null ? dpia.getResponsibleOu().getName() : "",
				dpia.getUserUpdatedDate(),
				dpia.getDpiaScreening() != null ? dpia.getDpiaScreening().getConclusion() : null // external dpias have no screening
		)).toList();



        // Oversights
        final List<AssetOversight> oversights = new ArrayList<>(
            assetOversightService.findByAssetOrderByCreationDateDesc(asset));

		model.addAttribute("asset", asset);
        model.addAttribute("changeableAsset", assetService.isEditable(asset));
		if (asset.getAiStatus() == ContainsAITechnologyEnum.YES) {
			model.addAttribute("aiAssessment", aiAssessmentMapper.toViewDTO(aiAssessmentService.getAssessment(asset),
					aiAssessmentService.getRequirementQuestions(), aiAssessmentService.getPersonalDataQuestions()));
		}
		model.addAttribute("relatedAssets", relatedAssets);
		model.addAttribute("openableRelatedAssetIds", relatedAssets.stream()
				.filter(r -> SecurityUtil.isOperationAllowed(Roles.READ_ALL) || (r instanceof Asset a && assetService.isOwning(a)))
				.map(Relatable::getId).collect(Collectors.toSet()));
        model.addAttribute("relatedAssetsRiskMap", assetService.getLatestRiskAssessment(relatedAssets));
		model.addAttribute("relatedIncidents", relatedIncidents);
		model.addAttribute("registers", registers);
		model.addAttribute("documents", documents);
		model.addAttribute("precautions", precautions);
		model.addAttribute("tasks", taskService.convertRelatableToTaskListDTO(relatedTasks));
		model.addAttribute("dataProcessing", asset.getDataProcessing());
		model.addAttribute("dpChoices", dataProcessingService.getChoices());
		model.addAttribute("acceptanceBasisChoices", acceptListIdentifiers);
		Relation relatedDbAsset = relationService.findRelatedToWithType(asset, RelationType.DBSASSET).stream().findFirst().orElse(null);
		if (relatedDbAsset != null) {
			Long dbsAssetId = (relatedDbAsset.getRelationAId() != null && !relatedDbAsset.getRelationAId().equals(asset.getId()) && relatedDbAsset.getRelationAType() != RelationType.ASSET)
					? relatedDbAsset.getRelationAId()
					: relatedDbAsset.getRelationBId();
			dBSAssetDao.findById(dbsAssetId).ifPresent(dbsAsset -> model.addAttribute("dbsAssetLink", "https://www.dbstilsyn.dk/itsystem/" + dbsAsset.getDbsId() + "/view"));
		}
        model.addAttribute("isKitos", assetService.isKitosLinked(asset));
        model.addAttribute("isOldKitos", assetService.isOldKitos(asset));
        model.addAttribute("isKitosUsage", asset.getProperties().stream().anyMatch(p -> p.getKey().equals(KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY)));
		addFieldMarks(model, asset);
        model.addAttribute("oversight", oversights.isEmpty() ? null : oversights.get(0));
        model.addAttribute("oversights", oversights);
		model.addAttribute("measuresForm", measuresForm);
		model.addAttribute("measuresForJs", measuresForJs);
        model.addAttribute("supplier", supplierService.getAll());
		model.addAttribute("dpiaForm", dpiaForm);
		model.addAttribute("relatedDPIAs", relatedDPIADTOs);
		model.addAttribute("dpiaRevisionTasks",asset.getDpias().stream().flatMap(dpia -> taskService.buildDPIARelatedTasks(dpia.getId(), true).stream()).toList());
		model.addAttribute("dpiaReports", buildDPIAReports(asset));
		model.addAttribute("responsibleUserNames", asset.getResponsibleUsers().stream().map(u -> u.getName() + "(" + u.getUserId() + ")").collect(Collectors.joining(", ")));
		model.addAttribute("managerNames", asset.getManagers().stream().map(u -> u.getName() + "(" + u.getUserId() + ")").collect(Collectors.joining(", ")));
		model.addAttribute("supplierName", asset.getSupplier() == null ? "" : asset.getSupplier().getName());
        model.addAttribute("defaultSendReportTo", asset.getResponsibleUsers().stream().filter(u -> StringUtils.hasLength(u.getEmail())).findFirst().orElse(null));
		ChoiceList list = choiceService.findChoiceList("supervision-model").orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Kunne ikke finde valg af tilsynsmodel typer"));
		List<ChoiceValue> values = list.getValues().stream().toList();
		model.addAttribute("supervisions", values);
		String riskAssessmentKitosLastSyncString = asset.getProperties().stream()
				.filter(p -> p.getKey().equals(KITOS_RISK_LAST_SYNC_PROPERTY_KEY))
				.map(p -> p.getValue())
				.findFirst().orElse(null);
		model.addAttribute("riskAssessmentKitosSyncObject", new RiskAssessmentKitosSync(asset.getId(), "AUTO", false, null, ""));
		model.addAttribute("riskAssessmentKitosLastSync", riskAssessmentKitosLastSyncString != null ? LocalDateTime.parse(riskAssessmentKitosLastSyncString) : null);

		String dpiaKitosLastSyncString = asset.getProperties().stream()
				.filter(p -> p.getKey().equals(KITOS_DPIA_LAST_SYNC_PROPERTY_KEY))
				.map(p -> p.getValue())
				.findFirst().orElse(null);
		model.addAttribute("dpiaKitosLastSync", dpiaKitosLastSyncString != null ? LocalDateTime.parse(dpiaKitosLastSyncString) : null);
		model.addAttribute("dpiaKitosSyncPossible",  !relatedDPIADTOs.isEmpty());

        // threat assessments
        model.addAttribute("threatAssessments", threatAssessments);
        final boolean threatExists = !threatAssessments.isEmpty();
        model.addAttribute("threatExists", threatExists);
        if (threatExists) {
            final ThreatAssessment newestThreatAssessment = threatAssessments.get(0);
            model.addAttribute("newestRisk", newestThreatAssessment);
            model.addAttribute("reversedScale", scaleService.getConsequenceScale().keySet().stream().sorted(Collections.reverseOrder()).collect(Collectors.toList()));
            model.addAttribute("riskScoreColorMap", scaleService.getScaleRiskScoreColorMap());
            model.addAttribute("riskProfiles", threatAssessmentService.buildRiskProfileDTOs(newestThreatAssessment));
            model.addAttribute("unfinishedTasks", taskService.buildRelatedTasks(threatAssessments, false));
        }

		final boolean canCreateThreatAssessment = SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)
				|| (SecurityUtil.canCreateAnalysis() && assetService.isOwning(asset));
		model.addAttribute("canCreateThreatAssessment", canCreateThreatAssessment);
		if (canCreateThreatAssessment) {
			final ThreatAssessment newRisk = new ThreatAssessment();
			newRisk.setThreatAssessmentType(ThreatAssessmentType.ASSET);
			model.addAttribute("risk", newRisk);
			model.addAttribute("threatCatalogs", catalogService.findAllVisible());
		}

		model.addAttribute("customSystemOwnerInput", settingsService.findBySettingKey(KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME));
		model.addAttribute("customSystemResponsibleInput", settingsService.findBySettingKey(KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME));
		model.addAttribute("customSystemOperationResponsibleInput", settingsService.findBySettingKey(KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME));
        model.addAttribute("allAssetTypes", choiceService.getAssetTypeChoiceList().getValues());
		model.addAttribute("allAssetCategories", choiceService.getAssetCategories());

		model.addAttribute("responsibleFieldChangeable", (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) || assetService.isResponsibleFor(asset))); // Those responsible for an asset can change who is responsible
		return "assets/view";
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("riskassessment/kitos")
	public String setKitosSync(@ModelAttribute final RiskAssessmentKitosSync body, HttpServletRequest request) throws JsonProcessingException {
		final Asset asset = assetService.get(body.assetId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		String kitosId = asset.getProperties().stream().filter(p -> p.getKey().equals(KitosConstants.KITOS_UUID_PROPERTY_KEY)).map(p -> p.getValue()).findFirst().orElse(null);
		boolean isKitos = kitosId != null;
		if (!os2complianceConfiguration.getIntegrations().getKitos().isEnabled() || !isKitos) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

		final List<Relatable> allRelatedTo = relationService.findAllRelatedTo(asset);
		final List<ThreatAssessment> threatAssessments = allRelatedTo.stream()
				.filter(r -> r.getRelationType() == RelationType.THREAT_ASSESSMENT)
				.map(ThreatAssessment.class::cast)
				.collect(Collectors.toList());
		threatAssessments.sort(Comparator.comparing(Relatable::getCreatedAt).reversed());

		ThreatAssessment newestThreatAssessment = null;
		if (!threatAssessments.isEmpty()) {
			newestThreatAssessment = threatAssessments.get(0);
		}

		// update last kitos risk sync property
		asset.getProperties().stream()
				.filter(p -> p.getKey().equals(KITOS_RISK_LAST_SYNC_PROPERTY_KEY))
				.findFirst()
				.ifPresentOrElse(
						p -> p.setValue(LocalDateTime.now().toString()),
						() -> asset.getProperties().add(Property.builder()
								.key(KITOS_RISK_LAST_SYNC_PROPERTY_KEY)
								.value(LocalDateTime.now().toString())
								.entity(asset)
								.build())
				);

		// create event
		String kitosUsageId = asset.getProperties().stream().filter(p -> p.getKey().equals(KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY)).map(p -> p.getValue()).findFirst().orElse(null);
		AssetRiskKitosEvent assetRiskKitosEvent = AssetRiskKitosEvent.builder()
				.assetId(body.assetId())
				.assetKitosItSystemUsageId(kitosUsageId)
				.riskAssessmentConducted(body.riskAssessmentConducted())
				.riskAssessmentConductedDate(body.riskAssessmentConductedDate)
				.result(body.result != null && !body.result.isBlank() ? RiskAssessment.valueOf(body.result) : null)
				.riskAssessmentName(body.fillOption.equals("AUTO") && newestThreatAssessment != null? newestThreatAssessment.getName() : null)
				.riskAssessmentUrl(body.fillOption.equals("AUTO")  && newestThreatAssessment != null? request.getScheme() + "://" + request.getServerName() + "/risks/" + newestThreatAssessment.getId() : null)
				.nextRiskAssessment(body.fillOption.equals("AUTO") && newestThreatAssessment != null && newestThreatAssessment.getNextRevision() != null ? Date.from(newestThreatAssessment.getNextRevision().atStartOfDay(ZoneId.systemDefault()).toInstant()) : null)
			.build();

		eventPublisher.publishEvent(QueueMessage.builder()
				.queue(KITOS_ASSET_RISK_CHANGED_QUEUE)
				.priority(1L)
				.body(JsonSimpleMessage.toJson(assetRiskKitosEvent))
			.build());

		return "redirect:/assets/" + body.assetId;
	}

	@RequireDeleteOwnerOnly
    @DeleteMapping("{id}")
    @ResponseStatus(value = HttpStatus.OK)
    @Transactional
    public void assetDelete(@PathVariable final Long id) {
        final Asset asset = assetService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ensureDeleteAllowed(asset);

        // All related checks should be deleted along with the asset
        final List<Task> tasks = taskService.findRelatedTasks(asset, t -> t.getTaskType() == TaskType.CHECK);
        taskService.deleteAll(tasks);

		Set<Long> supplierIds = new HashSet<>();

		// Add suppliers from mappings to the list
		asset.getSuppliers().stream()
				.map(AssetSupplierMapping::getSupplier)
				.map(Supplier::getId)
				.forEach(supplierIds::add);

		// Add direct suppler if exists
		if (asset.getSupplier() != null) {
			supplierIds.add(asset.getSupplier().getId());
		}

		// Clear the mapping relationships
		asset.getSuppliers().clear();

		// Clear direct supplier relationship
		if (asset.getSuppliers() != null) {
			asset.setSupplier(null);
		}

		// Delete the asset first (soft delete)
		assetService.delete(asset);

		// Check each supplier and see if it needs to be deleted
		Set<Long> suppliersToDelete = new HashSet<>();

		for (Long supplierId : supplierIds) {
			// Count active non-deleted assets that reference this supplier
			long mappingCount = assetSupplierMappingService.countBySupplierIdAndActiveAssets(supplierId);
			long directCount = assetService.countBySupplierId(supplierId);

			// If not active assets reference this supplier we mark for deletion
			if (mappingCount == 0 && directCount == 0) {
				suppliersToDelete.add(supplierId);
			}
		}

		// Delete suppliers that have no active asset references
		suppliersToDelete.forEach(supplierService::deleteById);
    }

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("dataprocessing")
	public String dataprocessing(@Valid @ModelAttribute final DataProcessingDTO body) {
		final Asset asset = assetService.get(body.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (body != null && asset.getDataProcessing() != null) {
			dataProcessingService.update(asset.getDataProcessing(), body);
		}

		asset.setDataProcessingAgreementStatus(body.getDataProcessingAgreementStatus());

		if (body.getDataProcessingAgreementDate() != null && !body.getDataProcessingAgreementDate().trim().isEmpty()) {
			String dateStr = body.getDataProcessingAgreementDate().trim().replaceFirst("^[,\\s]+", "");
			LocalDate parsedDate = null;
			for (DateTimeFormatter formatter : DATE_TIME_FORMATTERS) {
				try {
					parsedDate = LocalDate.parse(dateStr, formatter);
					break;
				} catch (DateTimeParseException ignored) {}
			}
			if (parsedDate == null) {
				throw new DateTimeParseException("Ugyldigt datoformat: " + dateStr, dateStr, 0);
			}
			asset.setDataProcessingAgreementDate(parsedDate);
		} else {
			asset.setDataProcessingAgreementDate(null);
		}

		asset.setDataProcessingAgreementLink(body.getDataProcessingAgreementLink());

		final List<DataProcessingCategoriesRegistered> registeredCategories = asset.getDataProcessing().getRegisteredCategories();
		if (asset.getTia().getRegisteredCategories() == null && registeredCategories != null) {
			asset.getTia().setRegisteredCategories(registeredCategories.stream()
					.map(DataProcessingCategoriesRegistered::getPersonCategoriesRegisteredIdentifier)
					.collect(Collectors.toSet()));
		}
		if (asset.getTia().getInformationTypes() == null && registeredCategories != null) {
			asset.getTia().setInformationTypes(registeredCategories.stream()
					.flatMap(d -> d.getPersonCategoriesInformationIdentifiers().stream())
					.collect(Collectors.toSet()));
		}

		return "redirect:/assets/" + body.getId();
	}
	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("measures")
    public String measures(@ModelAttribute final SaveMeasuresDTO measuresForm) {
        final Asset asset = assetService.get(measuresForm.getAssetId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

		asset.setAssetMeasureStatus(measuresForm.getAssetMeasureStatus());

        for (final SaveMeasureDTO answer : measuresForm.getMeasures()) {
            AssetMeasure existing = assetMeasuresDao.findByAssetAndMeasureIdentifier(asset, answer.getIdentifier()).orElse(null);
            if (existing == null) {
                existing = new AssetMeasure();
                existing.setAsset(asset);
                existing.setMeasure(choiceMeasuresDao.findByIdentifier(answer.getIdentifier()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
            }
            existing.setAnswer(answer.getAnswer());
            existing.setNote(answer.getNote());
            existing.setTask(answer.getTask());
            assetMeasuresDao.save(existing);
        }
        return "redirect:/assets/" + measuresForm.getAssetId();
    }

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("dpia")
    public String dpia(@ModelAttribute final AssetDPIAPageDTO dpiaForm) {
		// assets (class level) + DPIA are both required
		SecurityUtil.requireSection(Roles.SECTION_DPIA);
        final Asset asset = assetService.get(dpiaForm.getAssetId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        asset.setDpiaOptOut(dpiaForm.isOptOut());

//        final DataProtectionImpactAssessmentScreening dpiaScreening = asset.getDpiaScreening();
//        for (final DataProtectionImpactScreeningAnswerDTO question : dpiaForm.getQuestions()) {
//            final DataProtectionImpactScreeningAnswer foundAnswer = dpiaScreening.getDpiaScreeningAnswers().stream()
//                .filter(a -> a.getChoice().getIdentifier().equalsIgnoreCase(question.getChoice().getIdentifier()))
//                .findFirst().orElseGet(() -> {
//                    final DataProtectionImpactScreeningAnswer newAnswer = DataProtectionImpactScreeningAnswer.builder()
//                        .assessment(dpiaScreening)
//                        .choice(choiceDPIADao.findByIdentifier(question.getChoice().getIdentifier()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)))
//                        .build();
//                    dpiaScreening.getDpiaScreeningAnswers().add(newAnswer);
//                    return newAnswer;
//                });
//            foundAnswer.setAnswer(question.getAnswer());
//        }

//
//        if (asset.getDpia() == null) {
//            DPIA dpia = new DPIA();
//            dpia.setName(asset.getName()+" Konsekvensaanalyse");
//            dpia.setAsset(asset);
//            asset.setDpia(dpia);
//        }
//        asset.getDpia().setExternalLink(dpiaForm.getConsequenceLink());
//        asset.getDpia().setChecks(dpiaForm.getDpiaQuality());
//        asset.getDpia().setComment(dpiaForm.getComment());

        return "redirect:/assets/" + dpiaForm.getAssetId();
    }

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("edit")
    public String formEdit(@ModelAttribute final Asset asset) {
        final Asset existingAsset = assetService.get(asset.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Ownership must be read from the stored asset. The form locks the responsible/manager fields for
        // managers and for kitos assets, and unsubmitted fields would otherwise look like "no owners".
        if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(existingAsset)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

		// Those maintained by another system are locked in the form, so they are not submitted
		final Set<OwnableAssetField> locked = assetFieldOwnershipService.locked(existingAsset).keySet();
		for (final OwnableAssetField field : OwnableAssetField.values()) {
			if (!locked.contains(field)) {
				copyFromForm(field, asset, existingAsset);
			}
		}
        eventPublisher.publishEvent(AssetUpdatedEvent.builder()
                .asset(assetMapper.toEO(existingAsset))
            .build());


		return "redirect:/assets/" + existingAsset.getId();
    }

	private void copyFromForm(final OwnableAssetField field, final Asset form, final Asset asset) {
		switch (field) {
			case NAME -> {
				// Changed from the asset list
			}
			case ASSET_TYPE -> asset.setAssetType(form.getAssetType());
			case DESCRIPTION -> asset.setDescription(form.getDescription());
			case RESPONSIBLE_USERS -> asset.setResponsibleUsers(form.getResponsibleUsers());
			case MANAGERS -> {
				asset.getManagers().clear();
				asset.getManagers().addAll(form.getManagers());
			}
			case OPERATION_RESPONSIBLE_USERS -> asset.setOperationResponsibleUsers(form.getOperationResponsibleUsers());
			case DEPARTMENTS -> asset.setDepartments(form.getDepartments());
			case SUPPLIER -> asset.setSupplier(form.getSupplier());
			case ACTIVE -> assetService.setActive(asset, form.isActive());
			case CRITICALITY -> asset.setCriticality(form.getCriticality());
			case ASSET_STATUS -> asset.setAssetStatus(form.getAssetStatus());
			case ASSET_CATEGORY -> asset.setAssetCategory(assetService.validAssetCategory(form.getAssetCategory()));
			case SOCIALLY_CRITICAL -> asset.setSociallyCritical(form.isSociallyCritical());
			case AI_STATUS -> {
				// ai_status is not nullable, so an empty selection keeps the current value
				if (form.getAiStatus() != null) {
					asset.setAiStatus(form.getAiStatus());
				}
			}
			case EMERGENCY_PLAN_LINK -> asset.setEmergencyPlanLink(form.getEmergencyPlanLink());
			case RE_ESTABLISHMENT_PLAN_LINK -> asset.setReEstablishmentPlanLink(form.getReEstablishmentPlanLink());
			case CONTRACT_LINK -> asset.setContractLink(form.getContractLink());
			case CONTRACT_DATE -> asset.setContractDate(form.getContractDate());
			case CONTRACT_TERMINATION -> asset.setContractTermination(form.getContractTermination());
			case TERMINATION_NOTICE -> asset.setTerminationNotice(form.getTerminationNotice());
			// Editable for kitos assets as well, the value is pushed back to OS2kitos by AssetUpdatedEvent
			case ARCHIVE -> asset.setArchive(form.getArchive());
			case PRODUCT_LINKS -> {
				asset.getProductLinks().clear();
				for (final AssetProductLink link : form.getProductLinks()) {
					if (link.getUrl() != null && !link.getUrl().isBlank()) {
						link.setAsset(asset);
						asset.getProductLinks().add(link);
					}
				}
			}
		}
	}

	@RequireUpdateOwnerOnly
    @GetMapping("subsupplier")
	public String subsupplierForm(final Model model, @RequestParam(name = "id", required = false) final Long id, @RequestParam(name = "asset", required = true) final Long assetId) {
		final ChoiceList acceptanceBasisChoices = choiceService.findChoiceList("dp-supplier-accept-list")
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Could not find AcceptanceBasis Choices"));

		model.addAttribute("allSuppliers", supplierService.getAll());

		if (id == null) {
			final Asset asset = assetService.get(assetId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			model.addAttribute("assetId", asset.getId());
			model.addAttribute("subsupplier", new AssetSupplierMapping());
			model.addAttribute("formId", "subSupplierForm");
			model.addAttribute("formTitle", "Ny underleverandør");
			model.addAttribute("choices", acceptanceBasisChoices);
		} else {
			final Asset asset = assetService.get(assetId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			final AssetSupplierMapping subsupplier = asset.getSuppliers().stream().filter(s -> Objects.equals(s.getId(), id)).findAny()
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

			model.addAttribute("assetId", asset.getId());
			model.addAttribute("subsupplier", subsupplier);
			model.addAttribute("formId", "subSupplierForm");
			model.addAttribute("formTitle", "Rediger underleverandør");
			model.addAttribute("choices", acceptanceBasisChoices);
		}
		return "assets/fragments/subsupplier";
	}

	record AssetSupplierDTO(long id, long assetId, long supplier, String service, ThirdCountryTransfer thirdCountryTransfer, String acceptanceBasis) {}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("subsupplier")
	public String subsupplierCreateOrEdit(@Valid @ModelAttribute final AssetSupplierDTO body) {
		final Asset asset = assetService.get(body.assetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		final Optional<AssetSupplierMapping> subSupplier = asset.getSuppliers().stream().filter(s -> Objects.equals(s.getId(), body.id)).findAny();
		final Supplier supplier = supplierService.get(body.supplier).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (subSupplier.isPresent()) {
			//Edit
			if (!(SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) ||
					(SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY) && assetService.isOwning(asset)))) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			subSupplier.get().setSupplier(supplier);
			subSupplier.get().setAcceptanceBasis(body.acceptanceBasis);
			subSupplier.get().setService(body.service);
			subSupplier.get().setThirdCountryTransfer(body.thirdCountryTransfer);
		} else {
			//Create
			if (!(SecurityUtil.isOperationAllowed(Roles.CREATE_ALL) ||
					(SecurityUtil.isOperationAllowed(Roles.CREATE_OWNER_ONLY) && assetService.isOwning(asset)))) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			final AssetSupplierMapping newSubsupplier = new AssetSupplierMapping();
			newSubsupplier.setAsset(asset);
			newSubsupplier.setSupplier(supplier);
			newSubsupplier.setAcceptanceBasis(body.acceptanceBasis);
			newSubsupplier.setService(body.service);
			newSubsupplier.setThirdCountryTransfer(body.thirdCountryTransfer);
			asset.getSuppliers().add(newSubsupplier);
		}
		return "redirect:/assets/" + asset.getId();
	}

	@RequireDeleteOwnerOnly
	@Transactional
	@DeleteMapping("subsupplier")
	public String subSupplierDelete(@RequestParam(name = "id") final Long id, @RequestParam(name = "asset") final Long assetId) {
		final Asset asset = assetService.get(assetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ensureDeleteAllowed(asset);
		final AssetSupplierMapping subsupplier = asset.getSuppliers().stream().filter(s -> Objects.equals(s.getId(), id)).findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		asset.getSuppliers().remove(subsupplier);
		return "/assets/" + asset.getId();
	}

	private void ensureDeleteAllowed(final Asset asset) {
		if (!(SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) || (SecurityUtil.isOperationAllowed(Roles.DELETE_OWNER_ONLY) && assetService.isOwning(asset)))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
	}

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("oversight")
    public String oversightSettings(@Valid @ModelAttribute final DataProcessingOversightDTO body) {
        final Asset asset = assetService.get(body.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
		boolean isDbs = false;
		if (body.getSupervisoryModelId() != null) {
			ChoiceValue supervisoryModel = choiceValueService.findById(body.getSupervisoryModelId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid supervisory model"));
			asset.setSupervisoryModel(supervisoryModel);
			isDbs = supervisoryModel.getIdentifier().startsWith("supervision-model-dbs-123456");

			if (body.getAdditionalSupervisoryModelIds() != null) {
				Set<ChoiceValue> additionalModels = body.getAdditionalSupervisoryModelIds().stream()
						.map(choiceValueService::findById)
						.filter(Optional::isPresent)
						.map(Optional::get)
						.collect(Collectors.toSet());
				asset.setAdditionalSupervisoryModels(additionalModels);
			} else {
				asset.getAdditionalSupervisoryModels().clear();
			}
		}

		asset.setDataProcessingAgreementStatus(body.getDataProcessingAgreementStatus());
		asset.setDataProcessingAgreementDate(body.getDataProcessingAgreementDate());
		asset.setDataProcessingAgreementLink(body.getDataProcessingAgreementLink());
        asset.setNextInspection(body.getNextInspection());
        if (body.getNextInspectionDate() == null || isDbs) {
            asset.setNextInspectionDate(assetService.getNextInspectionByInterval(asset, LocalDate.now()));
        } else {
            asset.setNextInspectionDate(body.getNextInspectionDate());
        }
        assetOversightService.setOversightResponsible(asset, body.getOversightResponsibleUser());

        assetOversightService.createOrUpdateAssociatedOversightCheck(asset);
        return "redirect:/assets/" + asset.getId();
    }

    record AssetOversightDTO (Long id, Set<Long> assetIds, User responsibleUser, ChoiceValue supervisionModel, Long supervisionModelId, @Size(max = 4096) String conclusion, String dbsLink, String internalDocumentationLink, ColorStatus status, @DateTimeFormat(pattern = "dd/MM-yyyy") LocalDate creationDate, @DateTimeFormat(pattern = "dd/MM-yyyy") LocalDate newInspectionDate, String redirect) {
    }
	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("oversight/edit")
    public String oversightCreateOrEdit(@Valid @ModelAttribute final AssetOversightDTO dto) {
		if (dto.assetIds.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}

		ChoiceValue supervisionModel = null;
		if (dto.supervisionModelId != null) {
			supervisionModel = choiceValueService.findById(dto.supervisionModelId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid supervision model"));
		}

		String redirectUrl = "";
		Long redirectId = 0L;
		for (Long assetId : dto.assetIds) {
			final Asset asset = assetService.get(assetId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			if(!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isOwning(asset)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			final Optional<AssetOversight> oversight = asset.getAssetOversights().stream().filter(s -> Objects.equals(s.getId(), dto.id)).findAny();
			if (oversight.isPresent()) {
				oversight.get().setCreationDate(dto.creationDate);
				oversight.get().setResponsibleUser(dto.responsibleUser);
				oversight.get().setSupervisionModel(supervisionModel);
				oversight.get().setConclusion(dto.conclusion);
				oversight.get().setStatus(dto.status);
				oversight.get().setDbsLink(dto.dbsLink);
				oversight.get().setInternalDocumentationLink(dto.internalDocumentationLink);

				if (dto.newInspectionDate == null) {
					asset.setNextInspectionDate(assetService.getNextInspectionByInterval(asset, oversight.get().getCreationDate()));
				} else {
					asset.setNextInspectionDate(dto.newInspectionDate);
				}
				oversight.get().setNewInspectionDate(asset.getNextInspectionDate());
			} else {
				final AssetOversight newOversight = new AssetOversight();
				newOversight.setConclusion(dto.conclusion);
				newOversight.setCreationDate(dto.creationDate);
				newOversight.setResponsibleUser(dto.responsibleUser);
				newOversight.setStatus(dto.status);
				newOversight.setSupervisionModel(supervisionModel);
				newOversight.setDbsLink(dto.dbsLink);
				newOversight.setInternalDocumentationLink(dto.internalDocumentationLink);
				newOversight.setNewInspectionDate(dto.newInspectionDate);
				assetOversightService.registerOversight(asset, newOversight);
			}

			if (redirectId == 0) {
				if (dto.redirect.equals("assets") || asset.getSupplier() == null) {
					redirectUrl = "redirect:/assets/";
					redirectId = asset.getId();
				} else {
					redirectUrl = "redirect:/suppliers/";
					redirectId = asset.getSupplier().getId();
				}
			}
		}

        return redirectUrl + redirectId;
    }

	@RequireReadOwnerOnly
    @GetMapping("oversight/{entityId}/{type}")
    public String oversightForm(final Model model, final @PathVariable("entityId") Long entityId, @PathVariable("type") final String type,
                                @RequestParam(name = "id", required = false) final Long id) {
        if(Objects.isNull(entityId)){
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Id blev ikke sendt med");
        }
		ChoiceList list = choiceService.findChoiceList("supervision-model").orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find Supervision Model Choices"));
		List<ChoiceValue> values = list.getValues().stream().filter(v -> v.getIdentifier().startsWith("supervision-model-")).toList();
		model.addAttribute("supervisions", values);
        if(type.equals("asset")) {
            final Asset asset = assetService.get(entityId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Det angivne id for aktiviteten findes ikke")
            );

            if (id == null) {
                model.addAttribute("oversight", new AssetOversightDTO(null, Set.of(asset.getId()), asset.getOversightResponsibleUser(), asset.getSupervisoryModel(), asset.getSupervisoryModel() != null ? asset.getSupervisoryModel().getId() : null, "", "", "", ColorStatus.RED, LocalDate.now(), LocalDate.now(), "assets"));
                model.addAttribute("inspectionType", asset.getNextInspection());
            } else {
                final AssetOversight assetOversight = asset.getAssetOversights().stream().filter(s -> Objects.equals(s.getId(), id)).findAny().orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Det angivne id for oversight findes ikke")
                );
                model.addAttribute("oversight", new AssetOversightDTO(assetOversight.getId(), Set.of(asset.getId()), assetOversight.getResponsibleUser(), assetOversight.getSupervisionModel(), assetOversight.getSupervisionModel() != null ? assetOversight.getSupervisionModel().getId() : null, assetOversight.getConclusion(), assetOversight.getDbsLink(), assetOversight.getInternalDocumentationLink(), assetOversight.getStatus(), assetOversight.getCreationDate(), assetOversight.getNewInspectionDate(), "assets"));
                model.addAttribute("inspectionType", asset.getNextInspection());
            }

            return "assets/fragments/oversightModal";
        }
        if(type.equals("supplier")) {
            final Supplier supplier = supplierService.get(entityId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Det angivne id findes ikke"));

            if (id == null) {
				ChoiceValue choiceValue = choiceValueService.findByIdentifier("supervision-model-sworn-statement-123456");
				model.addAttribute("oversight", new AssetOversightDTO(null, null, new User(), choiceValue, choiceValue != null ? choiceValue.getId() : null, "", "","", ColorStatus.RED, LocalDate.now(), LocalDate.now(), "suppliers"));
                model.addAttribute("supplier", supplier);
                model.addAttribute("inspectionType", null);
                model.addAttribute("supplierAssets", supplier.getAssets());
            } else {
                final AssetOversight assetOversight = assetOversightService.findById(id).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Det angivne id for oversight findes ikke")
                );
                model.addAttribute("oversight", new AssetOversightDTO(assetOversight.getId(), Set.of(assetOversight.getAsset().getId()), assetOversight.getResponsibleUser(), assetOversight.getSupervisionModel(), assetOversight.getSupervisionModel() != null ? assetOversight.getSupervisionModel().getId() : null, assetOversight.getConclusion(), assetOversight.getDbsLink(), assetOversight.getInternalDocumentationLink(), assetOversight.getStatus(), assetOversight.getCreationDate(), assetOversight.getNewInspectionDate(), "suppliers"));
                model.addAttribute("supplier", supplier);
                model.addAttribute("inspectionType", null);
                model.addAttribute("supplierAssets", supplier.getAssets());
            }
            return "assets/fragments/oversightModal";
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "typen fandtes ikke: understøttede er 'asset' og 'supplier'");
    }

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("tia")
	@ResponseBody
	public ResponseEntity<Void> tia(@ModelAttribute final Asset asset) {
		final TransferImpactAssessment existingTia = assetService.getEditableTia(asset.getId());

		final TransferImpactAssessment newTia = asset.getTia();
		if (newTia == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

		assetService.updateTiaContent(existingTia, newTia);
		return ResponseEntity.ok().build();
	}

	@RequireReadOwnerOnly
    @RequireConfiguration
    @GetMapping("dpia/schema")
    public String dpiaSchema(final Model model) {
        return "dpia/schema";
    }


    record TemplateSectionDTO(long id, Long sortKey, String identifier, String heading, String explainer, boolean canOptOut, boolean hasOptedOut, List<DPIATemplateQuestion> dpiaTemplateQuestions, long minQuestionSortKey, long maxQuestionSortKey) {}
	@RequireReadOwnerOnly
	@RequireConfiguration
	@GetMapping("dpia/schema/fragment")
    @Transactional
    public String editRelation(final Model model) {
        List<DPIATemplateSection> templateSections = dpiaTemplateSectionService.findAll().stream()
            .sorted(Comparator.comparing(DPIATemplateSection::getSortKey))
            .collect(Collectors.toList());

        List<TemplateSectionDTO> templateSectionDTOS = new ArrayList<>();
        for (DPIATemplateSection section : templateSections) {
            List<DPIATemplateQuestion> questions = section.getDpiaTemplateQuestions().stream().filter(q -> !q.isDeleted()).sorted(Comparator.comparing(DPIATemplateQuestion::getSortKey)).collect(Collectors.toList());
            // all questions in a section may have been deleted, the sort keys are then irrelevant as there is nothing to reorder
            long minSortKey = questions.isEmpty() ? 0 : questions.getFirst().getSortKey();
            long maxSortKey = questions.isEmpty() ? 0 : questions.getLast().getSortKey();
            TemplateSectionDTO dto = new TemplateSectionDTO(section.getId(), section.getSortKey(), section.getIdentifier(), section.getHeading(),
                section.getExplainer(), section.isCanOptOut(), section.isHasOptedOut(), questions, minSortKey, maxSortKey);
            templateSectionDTOS.add(dto);
        }

        model.addAttribute("templateSections", templateSectionDTOS);
        model.addAttribute("minSectionSortKey", templateSections.isEmpty() ? 0 : templateSections.getFirst().getSortKey());
        model.addAttribute("maxSectionSortKey", templateSections.isEmpty() ? 0 : templateSections.getLast().getSortKey());
        return "dpia/fragments/dpiaTemplateFragment";
    }

    record DPIATemplateQuestionForm(Long id, String title, String instructions, Long sectionId) {}
	@RequireReadOwnerOnly
    @RequireConfiguration
    @GetMapping("dpia/schema/question/form")
    public String questionForm(final Model model, @RequestParam(name = "id", required = false) final Long id) {
        model.addAttribute("action", "schema/question/form");
        if (id == null) {
            model.addAttribute("question", new DPIATemplateQuestionForm(null, "", "", null));
            model.addAttribute("formId", "createForm");
            model.addAttribute("instructionsId", "createInstructions");
            model.addAttribute("formTitle", "Nyt spørgsmål");
        } else {
            final DPIATemplateQuestion question = dpiaTemplateQuestionService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            model.addAttribute("question", new DPIATemplateQuestionForm(question.getId(), question.getQuestion(), question.getInstructions(), question.getDpiaTemplateSection().getId()));
            model.addAttribute("formId", "editForm");
            model.addAttribute("instructionsId", "editInstructions");
            model.addAttribute("formTitle", "Rediger spørgsmål");
        }

        List<DPIATemplateSection> templateSections = dpiaTemplateSectionService.findAll().stream()
            .sorted(Comparator.comparing(DPIATemplateSection::getSortKey))
            .collect(Collectors.toList());
        model.addAttribute("sections", templateSections);

        return "dpia/fragments/questionForm";
    }

	@RequireUpdateOwnerOnly
	@Transactional
	@RequireConfiguration
	@PostMapping("dpia/schema/question/form")
	public String formPost(@ModelAttribute final DPIATemplateQuestionForm dpiaTemplateQuestionForm) throws IOException {
		DPIATemplateSection section = dpiaTemplateSectionService.findById(dpiaTemplateQuestionForm.sectionId).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		if (!StringUtils.hasLength(dpiaTemplateQuestionForm.title)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

		if (dpiaTemplateQuestionForm.id != null) {
			DPIATemplateQuestion dpiaTemplateQuestion = dpiaTemplateQuestionService.findById(dpiaTemplateQuestionForm.id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			dpiaTemplateService.updateQuestion(dpiaTemplateQuestion, dpiaTemplateQuestionForm.title, dpiaTemplateQuestionForm.instructions, section);
		} else {
			dpiaTemplateService.createQuestion(section, dpiaTemplateQuestionForm.title, dpiaTemplateQuestionForm.instructions);
		}
		return "redirect:/assets/dpia/schema";
	}

    record DPIAReportDTO(long s3DocumentId, String approverName, String status, String date) {}
    private List<DPIAReportDTO> buildDPIAReports(Asset asset) {
        List<DPIAReport> result = new ArrayList<>();
        for (DPIA dpia : asset.getDpias()) {
            result.addAll(dpia.getDpiaReports());
        }
        result.sort(Comparator.comparing(s -> s.getDpiaReportS3Document().getTimestamp()));

        return result.stream().map(report -> {
            String date = report.getDpiaReportS3Document().getTimestamp().format(Constants.DK_DATE_FORMATTER);
            return new DPIAReportDTO(report.getDpiaReportS3Document().getId(), report.getReportApproverName(), report.getDpiaReportApprovalStatus().getMessage(), date);
        }).toList();
    }
}
