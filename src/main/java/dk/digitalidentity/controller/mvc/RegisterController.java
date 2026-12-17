package dk.digitalidentity.controller.mvc;

import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ConsequenceAssessmentDao;
import dk.digitalidentity.mapping.KLEMapper;
import dk.digitalidentity.model.KLELegalReferenceDTO;
import dk.digitalidentity.model.dto.DataProcessingDTO;
import dk.digitalidentity.model.dto.PurposeFormDTO;
import dk.digitalidentity.model.dto.RegisterAssetRiskDTO;
import dk.digitalidentity.model.dto.RelationDTO;
import dk.digitalidentity.model.dto.SelectionChoiceDTO;
import dk.digitalidentity.model.dto.SelectionDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.ConsequenceAssessment;
import dk.digitalidentity.model.entity.OrganisationAssessmentColumn;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.RelationProperty;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.RegisterSetting;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.model.entity.kle.KLEGroup;
import dk.digitalidentity.model.entity.kle.KLELegalReference;
import dk.digitalidentity.model.entity.kle.KLEMainGroup;
import dk.digitalidentity.model.entity.kle.KLESubject;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireRegister;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.ChoiceValueService;
import dk.digitalidentity.service.DataProcessingService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.RegisterAssetAssessmentService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.ScaleService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.kle.KLEGroupService;
import dk.digitalidentity.service.kle.KLELegalReferenceService;
import dk.digitalidentity.service.kle.KLEMainGroupService;
import dk.digitalidentity.service.kle.KLESubjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.time.Duration;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@Controller
@RequireRegister
@RequestMapping("registers")
@RequiredArgsConstructor
public class RegisterController {
    private final RegisterService registerService;
    private final RegisterAssetAssessmentService registerAssetAssessmentService;
    private final AssetService assetService;
    private final RelationService relationService;
    private final ChoiceService choiceService;
    private final OrganisationService organisationService;
    private final ConsequenceAssessmentDao consequenceAssessmentDao;
    private final ScaleService scaleService;
    private final DataProcessingService dataProcessingService;
    private final TaskService taskService;
    private final UserService userService;
	private final SettingsService settingsService;
	private final KLEMainGroupService kLEMainGroupService;
	private final KLEGroupService kLEGroupService;
	private final KLESubjectService kleSubjectService;
	private final KLELegalReferenceService kLELegalReferenceService;
	private final KLEMapper kleMapper;
	private final CatalogService catalogService;
	private final ChoiceValueService choiceValueService;

	@RequireReadOwnerOnly
	@GetMapping
	public String registerList(Model model) {

		model.addAttribute("superuser", SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY));
		model.addAttribute("statusChoices", choiceService.findChoiceValuesForListIdentifier("register-status").stream().toList());
		return "registers/index";
	}

	@RequireReadOwnerOnly
    @GetMapping("form")
    public String form(final Model model, @RequestParam(name = "id", required = false) final Long id) {
        if (id == null) {
			if (!SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
            model.addAttribute("register", new Register());
            model.addAttribute("formId", "createForm");
            model.addAttribute("formTitle", "Ny behandlingsaktivitet");
            model.addAttribute("action", "/registers/create");
        } else {
            final Register register = registerService.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			ensureEditingIsAllowed(register);
            model.addAttribute("register", register);
            model.addAttribute("formId", "editForm");
            model.addAttribute("formTitle", "Rediger behandlingsaktivitet");
            model.addAttribute("action", "/registers/list/" + register.getId() + "/update?showIndex=true");
        }
        return "registers/form";
    }

    @RequireCreateAll
    @Transactional
    @PostMapping("create")
    public String create(@ModelAttribute @Valid final Register register) {
		ChoiceValue choiceValue = choiceValueService.findByIdentifier(Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID);
		register.setStatus(choiceValue);
		// Et medsendt id ville få save() til at overskrive en eksisterende række
		register.setId(null);
        final Register saved = registerService.save(register);
        return "redirect:/registers/" + saved.getId();
    }

	@RequireCreateAll
	@Transactional
	@GetMapping("{id}/copy")
	public String copyForm(final Model model, @PathVariable final Long id) {
		final Register source = findReadableRegister(id);
		model.addAttribute("register", source);
		model.addAttribute("suggestedName", StringUtils.truncate("Kopi af " + source.getName(), RegisterService.NAME_MAX_LENGTH));
		model.addAttribute("nameMaxLength", RegisterService.NAME_MAX_LENGTH);
		return "registers/copyForm";
	}

	@RequireCreateAll
	@Transactional
	@PostMapping("{id}/copy")
	public String copy(@PathVariable final Long id, @RequestParam final String name) {
		final Register source = findReadableRegister(id);
		final String trimmedName = StringUtils.trimToEmpty(name);
		if (trimmedName.isEmpty() || trimmedName.length() > RegisterService.NAME_MAX_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ugyldigt navn");
		}

		final Register copy = registerService.copy(source, trimmedName);
		return "redirect:/registers/" + copy.getId();
	}

	// Same access rule as the view page
	private Register findReadableRegister(final Long id) {
		final Register register = registerService.findNotDeleted(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!SecurityUtil.isOperationAllowed(Roles.READ_ALL) && !registerService.isResponsibleFor(register)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		return register;
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("{id}/assessment")
	public String updateAssessment(@PathVariable final Long id,
			@ModelAttribute @Valid final ConsequenceAssessment assessment,
			@RequestParam(required = false) final String section) {
		final Optional<ConsequenceAssessment> existingOptional = consequenceAssessmentDao.findById(id);

		if (existingOptional.isPresent()) {
			final ConsequenceAssessment existing = existingOptional.get();
			ensureEditingIsAllowed(existing.getRegister());

			existing.setAssessment(assessment.getAssessment());
			existing.setConfidentialityRegistered(assessment.getConfidentialityRegistered());
			existing.setConfidentialityOrganisation(assessment.getConfidentialityOrganisation());
			existing.setConfidentialitySociety(assessment.getConfidentialitySociety());

			existing.setIntegrityRegistered(assessment.getIntegrityRegistered());
			existing.setIntegrityOrganisation(assessment.getIntegrityOrganisation());
			existing.setIntegritySociety(assessment.getIntegritySociety());

			existing.setAvailabilityRegistered(assessment.getAvailabilityRegistered());
			existing.setAvailabilityOrganisation(assessment.getAvailabilityOrganisation());
			existing.setAvailabilitySociety(assessment.getAvailabilitySociety());

			existing.setAuthenticitySociety(assessment.getAuthenticitySociety());

			existing.setSocietyReason(assessment.getSocietyReason());
			existing.setOrganisationReason(assessment.getOrganisationReason());
			existing.setRegisteredReason(assessment.getRegisteredReason());

			// Update organisation assessment columns from the incoming assessment
			updateOrganisationAssessmentColumns(existing, assessment);

		} else {
			assessment.setId(null);
			final Register register = registerService.findById(id)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
			if(SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY) && register.getResponsibleUsers().stream().map(User::getUuid).toList().contains(SecurityUtil.getPrincipalUuid())) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
			assessment.setRegister(register);
			register.setConsequenceAssessment(assessment);
			consequenceAssessmentDao.save(assessment);
		}

		return "redirect:/registers/" + id + (section != null ? "?section=" + section : "");
	}

	private void updateOrganisationAssessmentColumns(ConsequenceAssessment existing, ConsequenceAssessment incoming) {
		List<OrganisationAssessmentColumn> existingColumns = existing.getOrganisationAssessmentColumns();
		List<OrganisationAssessmentColumn> incomingColumns = incoming.getOrganisationAssessmentColumns() != null ?
				incoming.getOrganisationAssessmentColumns() : new ArrayList<>();

		// Create maps for efficient lookup
		Map<Long, OrganisationAssessmentColumn> existingByChoiceValueId = existingColumns.stream()
				.collect(Collectors.toMap(col -> col.getChoiceValue().getId(), col -> col));

		Map<Long, OrganisationAssessmentColumn> incomingByChoiceValueId = incomingColumns.stream()
				.collect(Collectors.toMap(col -> col.getChoiceValue().getId(), col -> col));

		// Find columns to remove (exist in current but not in incoming)
		List<OrganisationAssessmentColumn> toRemove = existingColumns.stream()
				.filter(col -> !incomingByChoiceValueId.containsKey(col.getChoiceValue().getId()))
				.toList();

		// Remove columns that are no longer present
		existingColumns.removeAll(toRemove);

		// Update existing columns and add new ones
		for (OrganisationAssessmentColumn incomingColumn : incomingColumns) {
			Long choiceValueId = incomingColumn.getChoiceValue().getId();
			OrganisationAssessmentColumn existingColumn = existingByChoiceValueId.get(choiceValueId);

			if (existingColumn != null) {
				// Update existing column if values have changed
				if (!Objects.equals(existingColumn.getAvailability(), incomingColumn.getAvailability()) ||
						!Objects.equals(existingColumn.getIntegrity(), incomingColumn.getIntegrity()) ||
						!Objects.equals(existingColumn.getConfidentiality(), incomingColumn.getConfidentiality())) {

					existingColumn.setAvailability(incomingColumn.getAvailability());
					existingColumn.setIntegrity(incomingColumn.getIntegrity());
					existingColumn.setConfidentiality(incomingColumn.getConfidentiality());
				}
			} else {
				// Add new column
				OrganisationAssessmentColumn newColumn = OrganisationAssessmentColumn.builder()
						.choiceValue(incomingColumn.getChoiceValue())
						.availability(incomingColumn.getAvailability())
						.integrity(incomingColumn.getIntegrity())
						.confidentiality(incomingColumn.getConfidentiality())
						.consequenceAssessment(existing)
						.build();
				existingColumns.add(newColumn);
			}
		}
	}

	@RequireUpdateOwnerOnly
    @PostMapping("{id}/update")
	public String update(@PathVariable final Long id,
			@RequestParam(value = "showIndex", required = false, defaultValue = "false") final boolean showIndex,
			@RequestParam(value = "name", required = false) @Valid final String name,
			@RequestParam(value = "description", required = false) @Valid final String description,
			@RequestParam(value = "responsibleOus", required = false) @Valid final Set<String> responsibleOuUuids,
			@RequestParam(value = "departments", required = false) @Valid final Set<String> departmentUuids,
			@RequestParam(value = "responsibleUsers", required = false) @Valid final Set<String> responsibleUserUuids,
			@RequestParam(value = "customResponsibleUsers", required = false) @Valid final Set<String> customResponsibleUserUuids,
			@RequestParam(value = "criticality", required = false) final Criticality criticality,
			@RequestParam(value = "emergencyPlanLink", required = false) final String emergencyPlanLink,
			@RequestParam(value = "informationResponsible", required = false) final String informationResponsible,
			@RequestParam(value = "registerRegarding", required = false) final Set<ChoiceValue> registerRegarding,
			@RequestParam(value = "securityPrecautions", required = false) final String securityPrecautions,
			@RequestParam(required = false) final String section,
			@RequestParam(value = "status", required = false) final Long statusId,
			@RequestParam(value = "mainGroups", required = false) final Set<String> mainGroupIds,
			@RequestParam(value = "groups", required = false) final Set<String> groupIds,
			@RequestParam(value = "subjects", required = false) final Set<String> subjectIds
			) {
        final Register register = registerService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ensureEditingIsAllowed(register);
        if (name != null) {
            register.setName(name);
        }
        if (description != null) {
            register.setDescription(description);
        }
        if (responsibleOuUuids != null && !responsibleOuUuids.isEmpty()) {
            final List<OrganisationUnit> responsibleOus = organisationService.findAllByUuids(responsibleOuUuids);
            register.setResponsibleOus(responsibleOus);
        } else {
            register.setResponsibleOus(null);
        }
        if (departmentUuids != null && !departmentUuids.isEmpty()) {
            final List<OrganisationUnit> departmentOus = organisationService.findAllByUuids(departmentUuids);
            register.setDepartments(departmentOus);
        } else {
            register.setDepartments(null);
        }
        if (responsibleUserUuids != null && !responsibleUserUuids.isEmpty()) {
            final List<User> responsibleUsers = userService.findAllByUuids(responsibleUserUuids);
            register.setResponsibleUsers(responsibleUsers);
        } else {
            register.setResponsibleUsers(null);
        }
		if (customResponsibleUserUuids != null && !customResponsibleUserUuids.isEmpty()) {
			final List<User> customResponsibleUsers = userService.findAllByUuids(customResponsibleUserUuids);
			register.setCustomResponsibleUsers(customResponsibleUsers);
		} else {
			register.setCustomResponsibleUsers(new ArrayList<>());
		}
        if (emergencyPlanLink != null) {
            register.setEmergencyPlanLink(emergencyPlanLink);
        }
        if (informationResponsible != null) {
            register.setInformationResponsible(informationResponsible);
        }
		register.setRegisterRegarding(registerRegarding);

		if (securityPrecautions != null) {
			register.setSecurityPrecautions(securityPrecautions);
		}
        if (criticality != null) {
            register.setCriticality(criticality);
        }
		if (statusId != null) {
			ChoiceValue status = choiceValueService.findById(statusId)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status"));
			register.setStatus(status);
		}

		if (mainGroupIds != null && !mainGroupIds.isEmpty()) {
			register.setKleMainGroups(kLEMainGroupService.getAllByMainGroupNumbers(mainGroupIds));
		} else {
			register.setKleMainGroups(new HashSet<>());
		}
		if (groupIds != null && !groupIds.isEmpty()) {
			register.setKleGroups(kLEGroupService.getAllByGroupNumbers(groupIds));
		} else {
			register.setKleGroups(new HashSet<>());
		}
		if (subjectIds != null && !subjectIds.isEmpty()) {
			register.setKleSubjects(kleSubjectService.findAllBySubjectNumbers(subjectIds));
		} else {
			register.setKleSubjects(new HashSet<>());
		}

        registerService.save(register);
        return showIndex ? "redirect:/registers" : "redirect:/registers/" + id + (section != null ? "?section=" + section : "");
    }

	@PostMapping("list/{id}/update")
	public String update(@PathVariable final Long id,
			@RequestParam(value = "showIndex", required = false, defaultValue = "false") final boolean showIndex,
			@RequestParam(required = false) final String section,
			@RequestParam(value = "name", required = false) @Valid final String name,
			@RequestParam(value = "responsibleOus", required = false) @Valid final Set<String> responsibleOuUuids,
			@RequestParam(value = "responsibleUsers", required = false) @Valid final Set<String> responsibleUserUuids
	) {
		final Register register = registerService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ensureEditingIsAllowed(register);
		if (name != null) {
			register.setName(name);
		}

		if (responsibleOuUuids != null && !responsibleOuUuids.isEmpty()) {
			final List<OrganisationUnit> responsibleOus = organisationService.findAllByUuids(responsibleOuUuids);
			register.setResponsibleOus(responsibleOus);
		} else {
			register.setResponsibleOus(null);
		}

		if (responsibleUserUuids != null && !responsibleUserUuids.isEmpty()) {
			final List<User> responsibleUsers = userService.findAllByUuids(responsibleUserUuids);
			register.setResponsibleUsers(responsibleUsers);
		} else {
			register.setResponsibleUsers(null);
		}

		registerService.save(register);
		return showIndex ? "redirect:/registers" : "redirect:/registers/" + id + (section != null ? "?section=" + section : "");
	}

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("{id}/purpose")
    public String purpose(@PathVariable final Long id, @ModelAttribute PurposeFormDTO form) {
        final Register register = registerService.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ensureEditingIsAllowed(register);

		setPurposeAttributes(register, form);
		registerService.save(register);
        return "redirect:/registers/" + id + "?section=purpose";
    }

	private void setPurposeAttributes(Register register, PurposeFormDTO form) {
		if (form.purpose() != null) {
			register.setPurpose(form.purpose());
		}
		if (form.gdprChoices() != null) {
			register.setGdprChoices(form.gdprChoices());
		}
		if (form.purposeNotes() != null) {
			register.setPurposeNotes(form.purposeNotes());
		}
		if (form.consent() != null) {
			register.setConsent(form.consent());
		}
		if (form.supplementalLegalBasis() != null) {
			register.setSupplementalLegalBasis(form.supplementalLegalBasis());
		}
		if (form.informationObligation() != null) {
			register.setInformationObligation(form.informationObligation());
		}
		if (form.informationObligationDesc() != null) {
			register.setInformationObligationDesc(form.informationObligationDesc());
		}
		if (form.otherLegalReferences() != null) {
			register.setOtherLegalReferences(form.otherLegalReferences());
		}
		if (form.relevantLegalReferences() != null && !form.relevantLegalReferences().isEmpty()) {
			register.setRelevantKLELegalReferences(kLELegalReferenceService.getAllWithAccessionNumberIn(form.relevantLegalReferences()));
		} else {
			register.setRelevantKLELegalReferences(new HashSet<>());
		}
	}

	@RequireUpdateOwnerOnly
    @Transactional
    @PostMapping("{id}/dataprocessing")
    public String dataProcessing(@PathVariable final Long id, @Valid @ModelAttribute final DataProcessingDTO body) {
        final Register register = registerService.findById(body.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        ensureEditingIsAllowed(register);
        dataProcessingService.update(register.getDataProcessing(), body);
        return "redirect:/registers/" + id + "?section=dataprocessing";
    }

	@RequireReadOwnerOnly
	@Transactional
    @GetMapping("{id}")
    public String view(final Model model, @PathVariable final Long id,
                       @RequestParam(required = false) final String section) {
        final Register register = registerService.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		// Users without read-all may only open what they are responsible for (same rule as the list)
		if (!SecurityUtil.isOperationAllowed(Roles.READ_ALL) && !registerService.isResponsibleFor(register)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
        final ConsequenceAssessment assessment = consequenceAssessmentDao.findById(id)
                .orElse(new ConsequenceAssessment());
        final List<Relatable> allRelatedTo = relationService.findAllRelatedTo(register);
        final ChoiceList gdprP6ChoiceList = choiceService.findChoiceList("register-gdpr-p6")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find GDPR Choices"));
        final List<ChoiceValue> gdprP6Choices = sortChoicesAlpha(gdprP6ChoiceList);
        final ChoiceList gdprP7ChoiceList = choiceService.findChoiceList("register-gdpr-p7")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find GDPR Choices"));
        final List<ChoiceValue> gdprP7Choices = sortChoicesAlpha(gdprP7ChoiceList);
        final ChoiceList gdprChoiceList = choiceService.findChoiceList("register-gdpr")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not find GDPR Choices"));
        final List<ChoiceValue> gdprChoices = gdprChoiceList.getValues().stream()
                .sorted(ChoiceService.GDPR_ORDER)
                .toList();

        final List<RelationDTO<Register, Relatable>> relatedAssets = relationService.findRelations(register, RelationType.ASSET);
        final List<Pair<Integer, AssetSupplierMapping>> assetSupplierMappingList = registerAssetAssessmentService.assetSupplierMappingList(relatedAssets);
        final List<RegisterAssetRiskDTO> assetThreatAssessments = registerAssetAssessmentService.assetThreatAssessments(assetSupplierMappingList);

		final List<SelectionDTO> mainGroups = kLEMainGroupService.getAllActive().stream()
				.sorted(Comparator.comparing(KLEMainGroup::getMainGroupNumber))
				.map(mg -> new SelectionDTO(mg.getMainGroupNumber()+" "+mg.getTitle(), mg.getMainGroupNumber(), register.getKleMainGroups().contains(mg)))
				.toList();
		model.addAttribute("mainGroups", mainGroups);

		final Set<KLEGroup> kleGroups = kLEGroupService.getAllForMainGroups(register.getKleMainGroups());
		List<SelectionDTO> selection = kleGroups.stream()
				.sorted(Comparator.comparing(KLEGroup::getGroupNumber))
				.map(g -> new SelectionDTO(g.getGroupNumber() + " " + g.getTitle(), g.getGroupNumber(), register.getKleGroups().contains(g))).toList();
		model.addAttribute("kleGroups", selection);
		model.addAttribute("groupSubjects", kleGroups.stream()
				.flatMap(kleGroup -> kleGroup.getSubjects().stream())
				.sorted(Comparator.comparing(KLESubject::getSubjectNumber))
				.map(subject -> new SelectionDTO(
						subject.getSubjectNumber() + " " + subject.getTitle(),
						subject.getSubjectNumber(),
						register.getKleSubjects().contains(subject))).toList());

		final Set<String> selectedLegalReferenceAccessionNumbers = register.getRelevantKLELegalReferences().stream().map(KLELegalReference::getAccessionNumber).collect(Collectors.toSet());
		final Set<KLELegalReferenceDTO> kleLegalReferences = register.getKleGroups().stream()
				.flatMap(g -> g.getLegalReferences().stream())
				.map(kleMapper::toDTO)
				.peek(lr -> lr.setSelected(selectedLegalReferenceAccessionNumbers.contains(lr.getValue())))
				.collect(Collectors.toSet());

		kleLegalReferences.addAll(register.getKleSubjects().stream()
				.flatMap(kleSubject -> kleSubject.getLegalReferences().stream())
				.map(kleMapper::toDTO)
				.peek(lr -> lr.setSelected(selectedLegalReferenceAccessionNumbers.contains(lr.getValue())))
				.collect(Collectors.toSet()));

		model.addAttribute("kleLegalReferences", kleLegalReferences);
		model.addAttribute("selectedKleMainGroups", toSelectedMainGroupDTOs(register.getKleMainGroups(), register.getKleGroups(), register.getKleSubjects()));

		model.addAttribute("customResponsibleUserFieldName", settingsService.getString(RegisterSetting.CUSTOMRESPONSIBLEUSERFIELDNAME.getValue(), "Ansvarlig for udfyldelse"));

		model.addAttribute("recordOfProcessingActivityRegardingChoices", choiceService.findChoiceValuesForListIdentifier("record-of-processing-activity-regarding").stream()
				.map(cv -> new SelectionChoiceDTO(cv.getCaption(), cv.getId().toString(), register.getRegisterRegarding().contains(cv))));

		model.addAttribute("statusChoices", choiceService.findChoiceValuesForListIdentifier("register-status").stream().toList());

        model.addAttribute("section", section);
		model.addAttribute("changeableRegister", (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) || registerService.isResponsibleFor(register)));
		model.addAttribute("responsibleFieldChangeable", (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) || registerService.isResponsibleFor(register)));

        model.addAttribute("dpChoices", dataProcessingService.getChoices());
        model.addAttribute("dataProcessing", register.getDataProcessing());
        model.addAttribute("register", register);
        model.addAttribute("assessment", assessment);
        model.addAttribute("gdprChoices", gdprChoices);
        model.addAttribute("gdprP6Choices", gdprP6Choices);
        model.addAttribute("gdprP7Choices", gdprP7Choices);
        model.addAttribute("relatedDocuments", allRelatedTo.stream()
                .filter(r -> r.getRelationType() == RelationType.DOCUMENT)
				.toList());

		model.addAttribute("relatedTasks", taskService.convertRelatableToTaskListDTO(allRelatedTo));
        model.addAttribute("relatedAssets", relatedAssets);
        model.addAttribute("threatAssessments", allRelatedTo.stream()
            .filter(r -> r.getRelationType() == RelationType.THREAT_ASSESSMENT)
				.toList());
        model.addAttribute("assetThreatAssessments", assetThreatAssessments);
        model.addAttribute("scale", new TreeMap<>(scaleService.getConsequenceScale()));
        model.addAttribute("consequenceScale", scaleService.getConsequenceNumberDescriptions());
        model.addAttribute("relatedAssetsSubSuppliers", assetSupplierMappingList);
		model.addAttribute("threatCatalogs", catalogService.findAllVisible());
		model.addAttribute("risk",createThreatassessmentFormModelForRegister());
		model.addAttribute("superuser", SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY));

        model.addAttribute("organisationAssessmentColumnTypes", getOrganisationAssessmentColumnTypes());
        model.addAttribute("organisationAssessmentMap", getOrganisationAssessmentMap(assessment));

        return "registers/view";
    }

	private ThreatAssessment createThreatassessmentFormModelForRegister() {
		ThreatAssessment threatAssessment = new ThreatAssessment();
		threatAssessment.setThreatAssessmentType(ThreatAssessmentType.REGISTER);
		return threatAssessment;
	}

	private List<ChoiceValue> getOrganisationAssessmentColumnTypes() {
		return choiceService.findChoiceList("organisation-assessment-columns")
				.map(ChoiceList::getValues)
				.orElse(Collections.emptyList());
	}

	public Map<Long, OrganisationAssessmentColumn> getOrganisationAssessmentMap(ConsequenceAssessment assessment) {
		return assessment.getOrganisationAssessmentColumns().stream()
				.collect(Collectors.toMap(
						col -> col.getChoiceValue().getId(),
						col -> col
				));
	}

	record KLEKeywordDTO(String text, String actionFacetNr) {}
	record SelectedLegalReferenceDTO(String accessionNumber, String title, String paragraph) {}
	record SelectedKLESubjectDTO(String subjectNumber, String title, String preservationCode, String durationBeforeDeletion, String instructionText, List<KLEKeywordDTO> keywords, Set<SelectedLegalReferenceDTO> legalReferences){}
	record SelectedKLEGroupDTO (String groupNumber, String title, String instructionText, List<KLEKeywordDTO> keywords, List<SelectedKLESubjectDTO> subjects) {}
	record SelectedKleMainGroupDTO(String mainGroupNumber, String title, List<SelectedKLEGroupDTO> groups) {}

	private List<SelectedKleMainGroupDTO> toSelectedMainGroupDTOs(Set<KLEMainGroup> mainGroups, Set<KLEGroup> groups, Set<KLESubject> kleSubjects) {
		return mainGroups.stream().map(mg ->
						new SelectedKleMainGroupDTO(mg.getMainGroupNumber(), mg.getTitle(), mg.getKleGroups().stream()
								.filter(groups::contains)
								.map(group -> toSelectedKLEGroupDTO(group, kleSubjects))
								.sorted(Comparator.comparing(SelectedKLEGroupDTO::groupNumber))
								.toList()))
				.sorted(Comparator.comparing(SelectedKleMainGroupDTO::mainGroupNumber))
				.toList();
	}

	private SelectedKLEGroupDTO toSelectedKLEGroupDTO(KLEGroup group, Set<KLESubject> kleSubjects) {
		return new SelectedKLEGroupDTO(
				group.getGroupNumber(),
				group.getTitle(),
				group.getInstructionText(),
				group.getKeywords().stream()
						.map(k -> new KLEKeywordDTO(k.getText(), k.getHandlingsfacetNr()))
						.toList(),
				group.getSubjects().stream()
						.filter(kleSubjects::contains)
						.map(this::toSelectedKLESubjectDTO )
						.sorted(Comparator.comparing(SelectedKLESubjectDTO::subjectNumber))
						.toList());
	}

	private SelectedKLESubjectDTO toSelectedKLESubjectDTO(KLESubject subject) {
		return new SelectedKLESubjectDTO(
				subject.getSubjectNumber(),
				subject.getTitle(),
				subject.getPreservationCode(),
				durationToString(subject.getDurationBeforeDeletion()),
				subject.getInstructionText(),
				subject.getKeywords().stream()
						.map(k -> new KLEKeywordDTO(k.getText(), k.getHandlingsfacetNr()))
						.toList(),
				subject.getLegalReferences().stream()
						.map(this::selectedLegalReferenceDTO)
						.collect(Collectors.toSet()));
	}

	private SelectedLegalReferenceDTO selectedLegalReferenceDTO(KLELegalReference legalReference) {
		return new SelectedLegalReferenceDTO(
				legalReference.getAccessionNumber(),
				legalReference.getTitle(),
				legalReference.getParagraph());
	}

    @RequireDeleteOwnerOnly
    @DeleteMapping("{id}")
    @ResponseStatus(value = HttpStatus.OK)
    @Transactional
    public void registerDelete(@PathVariable final Long id) {
        final Register register = registerService.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) && !registerService.isResponsibleFor(register)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        // All related checks should be deleted along with the register
        final List<Task> tasks = taskService.findRelatedTasks(register, t -> t.getTaskType() == TaskType.CHECK);

        taskService.deleteAll(tasks);
        registerService.delete(register);
    }

	@RequireUpdateAll
    @GetMapping("{id}/relations/{relatedId}/{relatedType}")
    @Transactional
    public String editRelation(final Model model, @PathVariable final long id, @PathVariable final long relatedId, @PathVariable final RelationType relatedType) {
        final Register register = registerService.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final Relation relation = relationService.findRelationEntity(register, relatedId, relatedType);
        final Asset asset;
        if (relation.getRelationAType() == RelationType.ASSET) {
            asset = assetService.get(relation.getRelationAId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR));
        } else {
            asset = assetService.get(relation.getRelationBId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR));
        }
        model.addAttribute("relatableId", register.getId());
        model.addAttribute("relation", relation);
        model.addAttribute("asset", asset);
        model.addAttribute("relatedType", relatedType);
        model.addAttribute("properties", relation.getProperties().stream()
            .collect(Collectors.toMap(RelationProperty::getKey, RelationProperty::getValue)));
        return "registers/fragments/editAssetRelation";
    }

    private static void ensureEditingIsAllowed(final Register register) {
		boolean isResponsible = register.getResponsibleUsers().stream().map(User::getUuid).toList().contains(SecurityUtil.getPrincipalUuid())
				|| register.getCustomResponsibleUsers().stream().map(User::getUuid).toList().contains(SecurityUtil.getPrincipalUuid());

		if (!isResponsible && !SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private static List<ChoiceValue> sortChoicesAlpha(final ChoiceList gdprChoiceList) {
        return gdprChoiceList.getValues().stream()
                .sorted((a, b) -> a.getCaption().compareToIgnoreCase(b.getCaption()))
				.toList();
    }

	private String durationToString(final Duration duration) {
		if (duration == null) {
			return "Ikke angivet";
		}
		if (duration.isZero()) {
			return "0 timer";
		}

		List<String> parts = new ArrayList<>();

		// Convert duration to total days and remaining time
		long totalDays = duration.toDays();
		Duration remainingTime = duration.minusDays(totalDays);

		// Calculate years, months, and days
		long years = totalDays / 365;
		long remainingDaysAfterYears = totalDays % 365;
		long months = remainingDaysAfterYears / 30; // Approximate months
		long days = remainingDaysAfterYears % 30;

		// Get hours from remaining time
		long hours = remainingTime.toHours();

		// Add non-zero components to the result
		if (years > 0) {
			parts.add(years + " år");
		}

		if (months > 0) {
			parts.add(months + " måneder");
		}

		if (days > 0) {
			parts.add(days + " dage");
		}

		if (hours > 0) {
			parts.add(hours + " timer");
		}

		// Join parts with commas
		return String.join(", ", parts);
	}
}
