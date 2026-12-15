package dk.digitalidentity.service;

import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.RegisterDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.ThreatAssessmentResponseDao;
import dk.digitalidentity.dao.grid.RiskGridDao;
import dk.digitalidentity.event.ThreatAssessmentUpdatedEvent;
import dk.digitalidentity.exception.ThreatNotFoundException;
import dk.digitalidentity.model.dto.RegisterAssetRiskDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.ConsequenceAssessment;
import dk.digitalidentity.model.entity.CustomThreat;
import dk.digitalidentity.model.entity.Precaution;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.S3Document;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.RiskAssessment;
import dk.digitalidentity.model.entity.enums.TaskRepetition;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.model.entity.enums.ThreatDatabaseType;
import dk.digitalidentity.model.entity.enums.ThreatMethod;
import dk.digitalidentity.model.entity.grid.RiskGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.model.RiskDTO;
import dk.digitalidentity.service.model.RiskProfileDTO;
import dk.digitalidentity.service.model.TaskDTO;
import dk.digitalidentity.service.model.ThreatDTO;
import dk.digitalidentity.service.tag.TagableService;
import dk.digitalidentity.util.HtmlToPlainText;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.text.StringEscapeUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextRenderer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.ASSOCIATED_THREAT_ASSESSMENT_PROPERTY;
import static dk.digitalidentity.Constants.DK_DATE_FORMATTER;
import static dk.digitalidentity.integration.kitos.KitosConstants.*;
import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;
import static dk.digitalidentity.util.NullSafe.nullSafe;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThreatAssessmentService implements TagableService<ThreatAssessment> {
	private final RelationService relationService;
    private final RegisterDao registerDao;
    private final ScaleService scaleService;
    private final ThreatAssessmentDao threatAssessmentDao;
    private final TaskService taskService;
    private final UserService userService;
    private final TemplateEngine templateEngine;
    private final ChoiceService choiceService;
	private final SettingsService settingsService;
	private final ThreatAssessmentResponseDao threatAssessmentResponseDao;
	private final RiskGridDao riskGridDao;
	private final AssetDao assetDao;
	private final ApplicationEventPublisher eventPublisher;
	private final SupplierDao supplierDao;

	/**
	 * True if the currently logged-in user is considered responsible for the given threat assessment,
	 * meaning the user is either risk owner, assigned to sign the report, or system owner/system
	 * responsible on a related asset (cf. "Roller i OS2compliance")
	 */
	public boolean isResponsibleFor(ThreatAssessment threatAssessment) {
		final String userUuid = SecurityUtil.getPrincipalUuid();
		if (userUuid == null) {
			return false;
		}
		if (threatAssessment.getResponsibleUser() != null && userUuid.equals(threatAssessment.getResponsibleUser().getUuid())) {
			return true;
		}
		if (threatAssessment.getThreatAssessmentReportApprover() != null && userUuid.equals(threatAssessment.getThreatAssessmentReportApprover().getUuid())) {
			return true;
		}
		final List<Long> relatedAssetIds = relationService.findRelatedToWithType(threatAssessment, RelationType.ASSET).stream()
				.map(r -> r.getRelationAType() == RelationType.ASSET ? r.getRelationAId() : r.getRelationBId())
				.toList();
		return !relatedAssetIds.isEmpty() && assetDao.findAllByIdInAndDeletedFalse(relatedAssetIds).stream()
				.anyMatch(asset ->
						asset.getResponsibleUsers().stream().anyMatch(u -> userUuid.equals(u.getUuid()))
						|| asset.getManagers().stream().anyMatch(u -> userUuid.equals(u.getUuid())));
	}

	public record RelatedThreatAssessmentDTO(long id, String label, boolean active) {}

	public record RelatedThreatAssessmentGroupDTO(String elementName, List<RelatedThreatAssessmentDTO> threatAssessments) {}

	public record ThreatAssessmentActionsDTO(boolean canUpdate, boolean canCopy, boolean canDelete) {
		public boolean any() {
			return canUpdate || canCopy || canDelete;
		}
	}

	/**
	 * One group per asset, register or supplier the given assessment is about, each listing the readable
	 * assessments of the same type for that element, newest first. Groups where the given assessment is the
	 * only one are left out. Scenario assessments have no element and get no groups.
	 */
	public List<RelatedThreatAssessmentGroupDTO> findRelatedThreatAssessmentGroups(final ThreatAssessment activeThreatAssessment) {
		final RelationType elementType = switch (activeThreatAssessment.getThreatAssessmentType()) {
			case ASSET -> RelationType.ASSET;
			case REGISTER -> RelationType.REGISTER;
			case SUPPLIER -> RelationType.SUPPLIER;
			case SCENARIO -> null;
		};
		if (elementType == null) {
			return List.of();
		}

		return relationService.findAllRelatedTo(activeThreatAssessment).stream()
				.filter(element -> element.getRelationType() == elementType && !element.isDeleted())
				.sorted(Comparator.comparing(Relatable::getName, String.CASE_INSENSITIVE_ORDER))
				.map(element -> new RelatedThreatAssessmentGroupDTO(element.getName(), findRelatedThreatAssessments(element, activeThreatAssessment)))
				.filter(group -> group.threatAssessments().size() > 1)
				.toList();
	}

	private List<RelatedThreatAssessmentDTO> findRelatedThreatAssessments(final Relatable element, final ThreatAssessment activeThreatAssessment) {
		final List<Long> threatAssessmentIds = relationService.findRelatedToWithType(element, RelationType.THREAT_ASSESSMENT).stream()
				.map(r -> r.getRelationAType() == RelationType.THREAT_ASSESSMENT ? r.getRelationAId() : r.getRelationBId())
				.distinct()
				.toList();

		return threatAssessmentDao.findAllById(threatAssessmentIds).stream()
				.filter(ta -> ta.getThreatAssessmentType() == activeThreatAssessment.getThreatAssessmentType())
				.filter(this::canRead)
				.sorted(Comparator.comparing(ThreatAssessment::getCreatedAt).reversed())
				.map(ta -> new RelatedThreatAssessmentDTO(ta.getId(), buildLabel(ta), Objects.equals(ta.getId(), activeThreatAssessment.getId())))
				.toList();
	}

	private static String buildLabel(final ThreatAssessment threatAssessment) {
		final String date = threatAssessment.getCreatedAt().toLocalDate().format(DK_DATE_FORMATTER);
		return StringUtils.isNotBlank(threatAssessment.getName()) ? threatAssessment.getName() + " (" + date + ")" : date;
	}

	public ThreatAssessmentActionsDTO buildActions(final ThreatAssessment threatAssessment) {
		final boolean isResponsible = isResponsibleFor(threatAssessment);
		final boolean canUpdate = SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)
				|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY));
		final boolean canDelete = SecurityUtil.isOperationAllowed(Roles.DELETE_ALL)
				|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.DELETE_OWNER_ONLY));
		return new ThreatAssessmentActionsDTO(canUpdate, SecurityUtil.isOperationAllowed(Roles.CREATE_ALL), canDelete);
	}

	private boolean canRead(final ThreatAssessment threatAssessment) {
		return SecurityUtil.isOperationAllowed(Roles.READ_ALL)
				|| (SecurityUtil.isOperationAllowed(Roles.READ_OWNER_ONLY) && isResponsibleFor(threatAssessment));
	}

	public ThreatAssessment findByS3Document(S3Document s3Document) {
        return threatAssessmentDao.findByThreatAssessmentReportS3DocumentId(s3Document.getId());
    }
    public Optional<ThreatAssessment> findById(final Long assessmentId) {
        return threatAssessmentDao.findById(assessmentId);
    }

    public List<ThreatAssessment> findAll() {
        return threatAssessmentDao.findAll();
    }

	public Set<ThreatAssessment> findAllByTypesAndFromDateToDate(Collection<ThreatAssessmentType> types, LocalDate from, LocalDate to) {
		return threatAssessmentDao.findByThreatAssessmentTypeInAndCreatedAtBetween(types, from.atStartOfDay(), to.atTime(LocalTime.MAX));
	}

	public Set<ThreatAssessment> findLatestForAllAssets(LocalDate from, LocalDate to, List<Criticality> criticalities, boolean sociallyCriticalOnly, List<String> departmentUuids) {
		// inactive filters get a placeholder value since empty IN-lists cannot be bound
		final boolean criticalitiesActive = criticalities != null && !criticalities.isEmpty();
		final boolean departmentsActive = departmentUuids != null && !departmentUuids.isEmpty();
		return threatAssessmentDao.findLatestForAllAssetsBetweenDates(from.atStartOfDay(), to.atTime(LocalTime.MAX),
				criticalitiesActive, criticalitiesActive ? criticalities : List.of(Criticality.CRITICAL),
				sociallyCriticalOnly,
				departmentsActive, departmentsActive ? departmentUuids : List.of("-"));
	}

	public Set<ThreatAssessment> findAllForAssetsFiltered(LocalDate from, LocalDate to, List<Criticality> criticalities, boolean sociallyCriticalOnly, List<String> departmentUuids) {
		// inactive filters get a placeholder value since empty IN-lists cannot be bound
		final boolean criticalitiesActive = criticalities != null && !criticalities.isEmpty();
		final boolean departmentsActive = departmentUuids != null && !departmentUuids.isEmpty();
		return threatAssessmentDao.findAllForAssetsBetweenDatesFiltered(from.atStartOfDay(), to.atTime(LocalTime.MAX),
				criticalitiesActive, criticalitiesActive ? criticalities : List.of(Criticality.CRITICAL),
				sociallyCriticalOnly,
				departmentsActive, departmentsActive ? departmentUuids : List.of("-"));
	}

	public Set<ThreatAssessment> findLatestForAllRegisters(LocalDate from, LocalDate to){
		return threatAssessmentDao.findLatestForAllRegistersBetweenDates(from.atStartOfDay(), to.atTime(LocalTime.MAX));
	}

	public List<ThreatAssessment> findAllNotDeleted() {
		return threatAssessmentDao.findAllByDeletedFalse();
	}

	public Page<ThreatAssessment> getPaged(final int pageSize, final int page) {
		return threatAssessmentDao.findAll(PageRequest.of(page, pageSize, Sort.by("id")));
	}

    @Transactional
    public ThreatAssessment save(final ThreatAssessment assessment) {
        return threatAssessmentDao.save(assessment);
    }

    @Transactional
    public ThreatAssessment copy(final long sourceId) {
        final ThreatAssessment sourceAssessment = threatAssessmentDao.findById(sourceId).orElseThrow();
        final ThreatAssessment targetAssessment = new ThreatAssessment();
		final List<ThreatCatalog> sourceThreatCatalogs = sourceAssessment.getThreatCatalogs();
        targetAssessment.setName(sourceAssessment.getName());
        targetAssessment.setThreatAssessmentType(sourceAssessment.getThreatAssessmentType());
        targetAssessment.setResponsibleUser(sourceAssessment.getResponsibleUser());
        targetAssessment.setResponsibleOu(sourceAssessment.getResponsibleOu());
        targetAssessment.setRegistered(sourceAssessment.isRegistered());
        targetAssessment.setOrganisation(sourceAssessment.isOrganisation());
        targetAssessment.setInherit(sourceAssessment.isInherit());

        targetAssessment.setInheritedConfidentialityRegistered(sourceAssessment.getInheritedConfidentialityRegistered());
        targetAssessment.setInheritedConfidentialityOrganisation(sourceAssessment.getInheritedConfidentialityOrganisation());
        targetAssessment.setInheritedIntegrityRegistered(sourceAssessment.getInheritedIntegrityRegistered());
        targetAssessment.setInheritedIntegrityOrganisation(sourceAssessment.getInheritedIntegrityOrganisation());
        targetAssessment.setInheritedAvailabilityRegistered(sourceAssessment.getInheritedAvailabilityRegistered());
        targetAssessment.setInheritedAvailabilityOrganisation(sourceAssessment.getInheritedAvailabilityOrganisation());
        targetAssessment.setAssessment(sourceAssessment.getAssessment());
        final ThreatAssessment savedAssessment = threatAssessmentDao.save(targetAssessment);

		sourceThreatCatalogs.forEach(threatCatalog -> {
			savedAssessment.getThreatCatalogs().add(threatCatalog);
		});

        final List<CustomThreat> customThreats = sourceAssessment.getCustomThreats().stream()
            .map(c -> copyCustomThreat(savedAssessment, c))
            .toList();
        savedAssessment.getCustomThreats().addAll(customThreats);
        sourceAssessment.getThreatAssessmentResponses().forEach(sourceResponse -> {
            final ThreatAssessmentResponse copied = copyResponse(savedAssessment, customThreats, sourceResponse);
            final ThreatAssessmentResponse savedResponse = threatAssessmentResponseDao.save(copied);
            savedAssessment.getThreatAssessmentResponses().add(savedResponse);
            copyPrecautions(sourceResponse, savedResponse);
        });
        return savedAssessment;
    }

    private CustomThreat copyCustomThreat(final ThreatAssessment assessment, final CustomThreat c) {
        final CustomThreat target = new CustomThreat();
        target.setThreatAssessment(assessment);
        target.setThreatType(c.getThreatType());
        target.setDescription(c.getDescription());
        return target;
    }

    private ThreatAssessmentResponse copyResponse(final ThreatAssessment assessment, final List<CustomThreat> customThreats,
                                                         final ThreatAssessmentResponse sourceResponse) {
        final ThreatAssessmentResponse t = new ThreatAssessmentResponse();
		t.setNotRelevant(sourceResponse.isNotRelevant());
        t.setProbability(sourceResponse.getProbability());
        t.setConfidentialityRegistered(sourceResponse.getConfidentialityRegistered());
        t.setConfidentialityOrganisation(sourceResponse.getConfidentialityOrganisation());
        t.setIntegrityRegistered(sourceResponse.getIntegrityRegistered());
        t.setIntegrityOrganisation(sourceResponse.getIntegrityOrganisation());
        t.setAvailabilityRegistered(sourceResponse.getAvailabilityRegistered());
        t.setAvailabilityOrganisation(sourceResponse.getAvailabilityOrganisation());
        t.setProblem(sourceResponse.getProblem());
        t.setAdditionalMeasures(sourceResponse.getAdditionalMeasures());
        t.setMethod(sourceResponse.getMethod());
        t.setElaboration(sourceResponse.getElaboration());
        t.setResidualRiskConsequence(sourceResponse.getResidualRiskConsequence());
        t.setResidualRiskProbability(sourceResponse.getResidualRiskProbability());
        t.setThreatAssessment(assessment);
        t.setThreatCatalogThreat(sourceResponse.getThreatCatalogThreat());
        t.setName(sourceResponse.getName());
        final CustomThreat sourceCustomThreat = sourceResponse.getCustomThreat();
        if (sourceCustomThreat != null) {
            final CustomThreat customThreat = customThreats.stream()
                .filter(c -> StringUtils.equals(c.getThreatType(), sourceCustomThreat.getThreatType()) &&
                    StringUtils.equals(c.getDescription(), sourceCustomThreat.getDescription()))
                .findFirst().orElse(null);
            t.setCustomThreat(customThreat);
        }
		return t;
    }

	private void copyPrecautions(final ThreatAssessmentResponse source, final ThreatAssessmentResponse target) {
		final List<Relatable> precautions = relationService.findAllRelatedTo(source).stream()
			.filter(r -> r.getRelationType().equals(RelationType.PRECAUTION))
			.toList();
		if (!precautions.isEmpty()) {
			relationService.addRelations(target, precautions);
		}
	}

    @Transactional
    public void deleteById(final Long threatAssessmentId) {
		relationService.deleteRelatedTo(threatAssessmentId);
        threatAssessmentDao.deleteById(threatAssessmentId);
    }

    public Optional<Task> findAssociatedCheck(final ThreatAssessment assessment) {
        final List<Task> tasks = taskService.findTaskWithProperty(ASSOCIATED_THREAT_ASSESSMENT_PROPERTY, "" + assessment.getId());
        if (tasks == null || tasks.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(tasks.get(0));
    }

    @Transactional
    public void updateNextRevisionAssociatedTask(final ThreatAssessment assessment) {
        findAssociatedCheck(assessment)
            .ifPresent(t -> assessment.setNextRevision(t.getNextDeadline()));
    }

    @Transactional
    public Task createOrUpdateAssociatedCheck(final ThreatAssessment assessment) {
        final LocalDate deadline = assessment.getNextRevision();
        if (deadline != null && assessment.getRevisionInterval() != null) {
            final Task task = findAssociatedCheck(assessment).orElseGet(() -> createAssociatedCheck(assessment));
            task.setName("Risikovurdering af " + assessment.getName());
            task.setNextDeadline(assessment.getNextRevision());
            task.setResponsibleUsers(assessment.getResponsibleUser() != null ? Set.of(assessment.getResponsibleUser()) : Set.of(userService.currentUser()));
            task.setDescription("Revider risikovurdering af " + assessment.getName());
			task.setRepetition(assessment.getRevisionInterval().toTaskRepetition());
            return task;
        }
        return null;
    }

    private Task createAssociatedCheck(final ThreatAssessment assessment) {
        final Task task = new Task();
        task.setName("Revision af " + assessment.getName());
        task.setCreatedAt(LocalDateTime.now());
        task.getProperties().add(Property.builder()
            .entity(task)
            .key(ASSOCIATED_THREAT_ASSESSMENT_PROPERTY)
            .value("" + assessment.getId())
            .build()
        );
        task.setTaskType(TaskType.CHECK);
        task.setResponsibleUsers(Set.of(assessment.getResponsibleUser()));
        task.setNextDeadline(assessment.getNextRevision());
        task.setNotifyResponsible(true);
        final Task savedTask = taskService.saveTask(task);
        relationService.addRelation(assessment, task); // TODO Dont re-add
        return savedTask;
    }

    @Transactional
    public Task createAssociatedTask(final ThreatAssessment assessment) {
        if (assessment.getResponsibleUser() != null) {
            Task task = new Task();
            task.setName("Udfyld risikovurdering: " + assessment.getName());
            task.setTaskType(TaskType.TASK);
			task.setResponsibleUsers(Set.of(assessment.getResponsibleUser()));
            task.setNextDeadline(LocalDate.now().plusMonths(1));
            task.setRepetition(TaskRepetition.NONE);
            task = taskService.saveTask(task);

            relationService.addRelation(assessment, task);
            return task;
        }
        return null;
    }

    /**
     * Calculates the risk for assets related to a register.
     *
     * @param asset       The asset to calculate the risk for.
     * @param riskScale   The risk scale to be applied in the calculation.
     * @return An Optional containing the calculated RegisterAssetRiskDTO if a threat assessment is found for the asset,
     *         otherwise an empty Optional.
     */
    @Transactional
    public Optional<RegisterAssetRiskDTO> calculateRiskForRegistersRelatedAssets(final Asset asset, final Integer riskScale) {
        final List<Relation> relatedToWithType = relationService.findRelatedToWithType(asset, RelationType.THREAT_ASSESSMENT);
        return relatedToWithType.stream()
            .map(relation -> threatAssessmentDao.findById(relation.getRelationAType() == RelationType.THREAT_ASSESSMENT
                ? relation.getRelationAId() : relation.getRelationBId()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .max(Comparator.comparing(ThreatAssessment::getCreatedAt))
            .map(threatAssessment -> {
                final List<RiskProfileDTO> riskProfileDTOs = buildRiskProfileDTOs(threatAssessment);
                final Pair<Integer, Integer> highestRiskScore = findHighestRiskScore(riskProfileDTOs);
                final double riskProbability = highestRiskScore.getLeft();
                final double riskConsequence = highestRiskScore.getRight();
                final double weight = (riskScale != null && riskScale > 0) ? riskScale / 100.0 : 0;
                final RegisterAssetRiskDTO registerAssetRiskDTO = new RegisterAssetRiskDTO();
                registerAssetRiskDTO.setThreatAssessment(threatAssessment);
                registerAssetRiskDTO.setProbability((int)Math.ceil(riskProbability));
                registerAssetRiskDTO.setConsequence((int)Math.ceil(riskConsequence));
                registerAssetRiskDTO.setDate(registerAssetRiskDTO.getDate());
                registerAssetRiskDTO.setRiskScore(riskProbability * riskConsequence);
                registerAssetRiskDTO.setWeightedPct(riskScale);
                registerAssetRiskDTO.setWeightedConsequence(riskConsequence * weight);
                registerAssetRiskDTO.setWeightedRiskScore((riskConsequence * weight) * riskProbability);
                final RiskAssessment weightedAssessment =
                    scaleService.getRiskAssessmentForRisk((int)Math.ceil(riskProbability), (int)Math.ceil(riskConsequence * weight));
                registerAssetRiskDTO.setWeightedAssessment(weightedAssessment);
                return registerAssetRiskDTO;
            });
    }

	@Override
	@Transactional
	public Tag addTag(Long entityId, Tag tag) {
		ThreatAssessment entity = threatAssessmentDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(ThreatAssessment.class.getSimpleName() + " not found with id: " + entityId));

		entity.getTags().add(tag);
		threatAssessmentDao.save(entity);

		return tag;
	}

	@Override
	@Transactional
	public Tag removeTag(Long entityId, Long tagId) {
		ThreatAssessment entity = threatAssessmentDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(ThreatAssessment.class.getSimpleName() + " not found with id: " + entityId));

		Set<Tag> tags = entity.getTags();
		Tag tag = tags.stream().filter(t -> t.getId() == tagId).findAny().orElse(null);
		if (tag != null) {
			entity.getTags().remove(tag);
			threatAssessmentDao.save(entity);
		}
		return tag;
	}

	@Override
	public Class<ThreatAssessment> getEntityType() {
		return ThreatAssessment.class;
	}

	@Override
	public Set<Tag> findTagsByEntityId(Long entityId) {
		return threatAssessmentDao.findTagsByEntityId(entityId);
	}

	@Override
	public Set<Tag> findTagsByEntityIds(Collection<Long> entityIds) {
		return threatAssessmentDao.findTagsByEntityIds(entityIds);
	}

    /**
     * Find the highest risk score based on a list of RiskProfileDTO objects.
     * @param riskProfileDTOs The list of RiskProfileDTO objects containing the risk profile information.
     */
    private Pair<Integer, Integer> findHighestRiskScore(final List<RiskProfileDTO> riskProfileDTOs) {
        return riskProfileDTOs.stream()
            .max(Comparator.comparing(r -> r.getConsequence() * r.getProbability()))
            .map(r -> Pair.of(r.getProbability(), r.getConsequence()))
            .orElse(Pair.of(0, 0));
    }

    public RiskDTO calculateRiskFromRegisters(final List<Long> assetIds) {
		final List<Register> registers = relationService.findRelatedToWithType(assetIds, RelationType.REGISTER).stream()
				.map(r -> r.getRelationAType() == RelationType.REGISTER ? r.getRelationAId() : r.getRelationBId())
				.map(rid -> registerDao.findById(rid).orElse(null))
				.filter(Objects::nonNull)
				.toList();

		int highestRF = 0;
		int highestOF = 0;
		int highestSF = 0;
		int highestRI = 0;
		int highestOI = 0;
		int highestSI = 0;
		int highestRT = 0;
		int highestOT = 0;
		int highestST = 0;
		int highestSA = 0;

		for (final Register register : registers) {
			final ConsequenceAssessment consequenceAssessment = register.getConsequenceAssessment();
			if (consequenceAssessment == null) {
				continue;
			}

			if (consequenceAssessment.getConfidentialityRegistered() != null && consequenceAssessment.getConfidentialityRegistered() > highestRF) {
				highestRF = consequenceAssessment.getConfidentialityRegistered();
			}
			if (consequenceAssessment.getConfidentialityOrganisation() != null && consequenceAssessment.getConfidentialityOrganisation() > highestOF) {
				highestOF = consequenceAssessment.getConfidentialityOrganisation();
			}
			if (consequenceAssessment.getConfidentialitySociety() != null && consequenceAssessment.getConfidentialitySociety() > highestSF) {
				highestSF = consequenceAssessment.getConfidentialitySociety();
			}
			if (consequenceAssessment.getIntegrityRegistered() != null && consequenceAssessment.getIntegrityRegistered() > highestRI) {
				highestRI = consequenceAssessment.getIntegrityRegistered();
			}
			if (consequenceAssessment.getIntegrityOrganisation() != null && consequenceAssessment.getIntegrityOrganisation() > highestOI) {
				highestOI = consequenceAssessment.getIntegrityOrganisation();
			}
			if (consequenceAssessment.getIntegritySociety() != null && consequenceAssessment.getIntegritySociety() > highestSI) {
				highestSI = consequenceAssessment.getIntegritySociety();
			}
			if (consequenceAssessment.getAvailabilityRegistered() != null && consequenceAssessment.getAvailabilityRegistered() > highestRT) {
				highestRT = consequenceAssessment.getAvailabilityRegistered();
			}
			if (consequenceAssessment.getAvailabilityOrganisation() != null && consequenceAssessment.getAvailabilityOrganisation() > highestOT) {
				highestOT = consequenceAssessment.getAvailabilityOrganisation();
			}
			if (consequenceAssessment.getAvailabilitySociety() != null && consequenceAssessment.getAvailabilitySociety() > highestST) {
				highestST = consequenceAssessment.getAvailabilitySociety();
			}
			if (consequenceAssessment.getAuthenticitySociety() != null && consequenceAssessment.getAuthenticitySociety() > highestSA) {
				highestSA = consequenceAssessment.getAuthenticitySociety();
			}
		}

		return new RiskDTO(highestRF, highestOF, highestSF, highestRI, highestOI, highestSI, highestRT, highestOT, highestST, highestSA);
	}

    @Transactional
    public List<RiskProfileDTO> buildRiskProfileDTOs(final ThreatAssessment threatAssessment) {
        final List<RiskProfileDTO> riskProfiles = new ArrayList<>();
        final Map<String, List<ThreatDTO>> threatMap = buildThreatList(threatAssessment);
        for (final Map.Entry<String, List<ThreatDTO>> entry : threatMap.entrySet()) {
            for (final ThreatDTO threat: entry.getValue()) {
                final int highestConsequence = findHighestConsequence(threat);
                final int probability = threat.getProbability();

				if (probability < 1 || highestConsequence < 1) {
					continue;
				}

				riskProfiles.add(new RiskProfileDTO(threat.getIndex(), highestConsequence, buildConsequenceBreakdown(threat), probability, threat.getResidualRiskConsequence(), threat.getResidualRiskProbability()));
            }
        }
        return riskProfiles;
    }

    public Map<String, List<ThreatDTO>> buildThreatList(final ThreatAssessment threatAssessment) {
		if (threatAssessment.isFromExternalSource()) {
			return new HashMap<>();
		}
        final Map<String, List<ThreatDTO>> threatMap = new LinkedHashMap<>();
		for (ThreatCatalog threatCatalog : threatAssessment.getThreatCatalogs()) {
			for (final ThreatCatalogThreat threat : threatCatalog.getThreats()) {
				final ThreatAssessmentResponse response = threatAssessment.getThreatAssessmentResponses().stream()
						.filter(r -> r.getThreatCatalogThreat() != null && r.getThreatCatalogThreat().getIdentifier().equals(threat.getIdentifier()))
						.findAny().orElse(null);
				final ThreatDTO dto;
				if (response != null) {
					final List<Relatable> relatedPrecautions = relationService.findAllRelatedTo(response).stream().filter(r -> r.getRelationType().equals(RelationType.PRECAUTION)).collect(Collectors.toList());
					dto = new ThreatDTO(0, response.getId(), threat.getIdentifier(), ThreatDatabaseType.CATALOG, threat.getThreatType(), threat.getDescription(), response.isNotRelevant(), response.getProbability() != null ? response.getProbability() : -1, response.getConfidentialityRegistered() != null ? response.getConfidentialityRegistered() : -1, response.getIntegrityRegistered() != null ? response.getIntegrityRegistered() : -1, response.getAvailabilityRegistered() != null ? response.getAvailabilityRegistered() : -1, response.getConfidentialityOrganisation() != null ? response.getConfidentialityOrganisation() : -1, response.getIntegrityOrganisation() != null ? response.getIntegrityOrganisation() : -1, response.getAvailabilityOrganisation() != null ? response.getAvailabilityOrganisation() : -1, response.getConfidentialitySociety() != null ? response.getConfidentialitySociety() : -1, response.getIntegritySociety() != null ? response.getIntegritySociety() : -1, response.getAvailabilitySociety() != null ? response.getAvailabilitySociety() : -1,  response.getAuthenticitySociety() != null ? response.getAuthenticitySociety() : -1, response.getProblem(), response.getAdditionalMeasures(), relatedPrecautions, response.getMethod() == null ? ThreatMethod.NONE : response.getMethod(), response.getElaboration(), response.getResidualRiskConsequence() != null ? response.getResidualRiskConsequence() : -1, response.getResidualRiskProbability() != null ? response.getResidualRiskProbability() : -1);
					addRelatedTasks(response, dto);
				} else {
					dto = new ThreatDTO(0, 0, threat.getIdentifier(), ThreatDatabaseType.CATALOG, threat.getThreatType(), threat.getDescription(), false, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, null, null, new ArrayList<>(), ThreatMethod.NONE, null, -1, -1);
				}

				if (!threatMap.containsKey(threat.getThreatType())) {
					threatMap.put(threat.getThreatType(), new ArrayList<>());
				}
				threatMap.get(threat.getThreatType()).add(dto);
			}
		}

        int index = 0;
        for (final Map.Entry<String, List<ThreatDTO>> entry : threatMap.entrySet()) {
            for (final ThreatDTO threatDTO : entry.getValue()) {
                threatDTO.setIndex(index++);
            }
        }

        for (final CustomThreat threat : threatAssessment.getCustomThreats()) {
            final ThreatAssessmentResponse response = threatAssessment.getThreatAssessmentResponses().stream().filter(r -> r.getCustomThreat() != null && r.getCustomThreat().getId().equals(threat.getId())).findAny().orElse(null);
            final ThreatDTO dto;
            if (response != null) {
                final List<Relatable> relatedPrecautions = relationService.findAllRelatedTo(response).stream().filter(r -> r.getRelationType().equals(RelationType.PRECAUTION)).toList();
                dto = new ThreatDTO(threat.getId(), response.getId(), null, ThreatDatabaseType.CUSTOM, threat.getThreatType(), threat.getDescription(), response.isNotRelevant(), response.getProbability() != null ? response.getProbability() : -1, response.getConfidentialityRegistered() != null ? response.getConfidentialityRegistered() : -1, response.getIntegrityRegistered() != null ? response.getIntegrityRegistered() : -1, response.getAvailabilityRegistered() != null ? response.getAvailabilityRegistered() : -1, response.getConfidentialityOrganisation() != null ? response.getConfidentialityOrganisation() : -1, response.getIntegrityOrganisation() != null ? response.getIntegrityOrganisation() : -1, response.getAvailabilityOrganisation() != null ? response.getAvailabilityOrganisation() : -1, response.getConfidentialitySociety() != null ? response.getConfidentialitySociety() : -1, response.getIntegritySociety() != null ? response.getIntegritySociety() : -1, response.getAvailabilitySociety() != null ? response.getAvailabilitySociety() : -1,  response.getAuthenticitySociety() != null ? response.getAuthenticitySociety() : -1, response.getProblem(), response.getAdditionalMeasures(), relatedPrecautions, response.getMethod() == null ? ThreatMethod.NONE : response.getMethod(), response.getElaboration(), response.getResidualRiskConsequence() != null ? response.getResidualRiskConsequence() : -1, response.getResidualRiskProbability() != null ? response.getResidualRiskProbability() : -1);
                dto.setIndex(index++);
                addRelatedTasks(response, dto);
            } else {
                dto = new ThreatDTO(threat.getId(), 0, null, ThreatDatabaseType.CUSTOM, threat.getThreatType(), threat.getDescription(), false, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, null, null, new ArrayList<>(), ThreatMethod.NONE, null, -1, -1);
                dto.setIndex(index++);
            }

            if (!threatMap.containsKey(threat.getThreatType())) {
                threatMap.put(threat.getThreatType(), new ArrayList<>());
            }
            threatMap.get(threat.getThreatType()).add(dto);
        }



        return threatMap;
    }

    private void addRelatedTasks(final ThreatAssessmentResponse response, final ThreatDTO dto) {
        final List<Task> relatedTasks = relationService.findAllRelatedTo(response).stream().filter(r -> r.getRelationType() == RelationType.TASK).map(r -> (Task) r).toList();
        final List<TaskDTO> taskDTOS = new ArrayList<>();
        for (final Task relatedTask : relatedTasks) {
            taskDTOS.add(new TaskDTO(relatedTask.getId(), relatedTask.getName(), relatedTask.getTaskType(), relatedTask.getResponsibleUsers().stream()
					.map(User::getName)
					.collect(Collectors.joining(", ")), relatedTask.getNextDeadline().format(DK_DATE_FORMATTER), relatedTask.getNextDeadline().isBefore(LocalDate.now()), taskService.findHtmlStatusBadgeForTask(relatedTask)));
        }
        dto.setTasks(taskDTOS);
    }

    private int findHighestConsequence(final ThreatDTO threat) {
        return findHighestConsequence(threat.getRf(), threat.getRi(), threat.getRt(), threat.getOf(), threat.getOi(), threat.getOt(), threat.getSf(), threat.getSi(), threat.getSt(), threat.getSa());
    }

    // One line per subject (R=Registered, O=Organisation, S=Society) showing that subject's own highest
    // consequence value and which dimension (F=Fortrolighed, I=Integritet, T=Tilgængelighed, A=Autenticitet
    // — society only) it came from, e.g. "R: 3 · I". Subjects with no answered value are omitted.
    private String buildConsequenceBreakdown(final ThreatDTO threat) {
        final List<String> lines = new ArrayList<>();
        addConsequenceBreakdownLine(lines, "R", threat.getRf(), threat.getRi(), threat.getRt(), -1);
        addConsequenceBreakdownLine(lines, "O", threat.getOf(), threat.getOi(), threat.getOt(), -1);
        addConsequenceBreakdownLine(lines, "S", threat.getSf(), threat.getSi(), threat.getSt(), threat.getSa());
        return String.join("\n", lines);
    }

    private void addConsequenceBreakdownLine(final List<String> lines, final String subject, final int f, final int i, final int t, final int a) {
        final Map<String, Integer> dimensions = new LinkedHashMap<>();
        dimensions.put("F", f);
        dimensions.put("I", i);
        dimensions.put("T", t);
        dimensions.put("A", a);

        dimensions.entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .filter(highest -> highest.getValue() > 0)
            .ifPresent(highest -> lines.add(subject + ": " + highest.getValue() + " · " + highest.getKey()));
    }

    public void setThreatAssessmentColor(final ThreatAssessment savedThreatAssessment) {
		boolean residual = settingsService.getBoolean(Constants.RISK_ASSESSMENT_USE_RESIDUAL, true);
		RiskScoreDTO result = findHighestRiskScore(savedThreatAssessment, residual);

		if (result.highestRiskNotAcceptedRiskScore() != -1) {
            final RiskAssessment assessment =
                scaleService.getRiskAssessmentForRisk(result.globalHighestprobability(), result.globalHighestConsequence());
            savedThreatAssessment.setAssessment(assessment);
        } else {
            savedThreatAssessment.setAssessment(null);
        }

        threatAssessmentDao.save(savedThreatAssessment);
    }

	public RiskScoreDTO findHighestRiskScore(ThreatAssessment savedThreatAssessment, boolean useResidualRiskIfPresent) {
		int highestRiskNotAcceptedRiskScore = -1;
		int globalHighestprobability = -1;
		int globalHighestConsequence = -1;
		for (final ThreatAssessmentResponse threatAssessmentResponse : savedThreatAssessment.getThreatAssessmentResponses()) {
			int highestConsequence = findHighestConsequence(threatAssessmentResponse.getConfidentialityRegistered(), threatAssessmentResponse.getIntegrityRegistered(), threatAssessmentResponse.getAvailabilityRegistered(), threatAssessmentResponse.getConfidentialityOrganisation(), threatAssessmentResponse.getIntegrityOrganisation(), threatAssessmentResponse.getAvailabilityOrganisation(), threatAssessmentResponse.getConfidentialitySociety(), threatAssessmentResponse.getIntegritySociety(), threatAssessmentResponse.getAvailabilitySociety(), threatAssessmentResponse.getAuthenticitySociety());
			int probability = threatAssessmentResponse.getProbability() == null ? 0 : threatAssessmentResponse.getProbability();

			if (useResidualRiskIfPresent) {
				if (threatAssessmentResponse.getResidualRiskProbability() != null && threatAssessmentResponse.getResidualRiskProbability() != 0) {
					probability = threatAssessmentResponse.getResidualRiskProbability();
				}
				if (threatAssessmentResponse.getResidualRiskConsequence() != null && threatAssessmentResponse.getResidualRiskConsequence() != 0) {
					highestConsequence = threatAssessmentResponse.getResidualRiskConsequence();
				}
			}

			if (probability < 1 || highestConsequence < 1) {
				continue;
			}
			final int riskScore = probability * highestConsequence;
			if (riskScore > highestRiskNotAcceptedRiskScore) {
				highestRiskNotAcceptedRiskScore = riskScore;
				globalHighestprobability = probability;
				globalHighestConsequence = highestConsequence;
			}
		}
		return new RiskScoreDTO(highestRiskNotAcceptedRiskScore, globalHighestprobability, globalHighestConsequence);
	}

	public record RiskScoreDTO(int highestRiskNotAcceptedRiskScore, int globalHighestprobability, int globalHighestConsequence) {}

	public int findHighestConsequence(final Integer rf, final Integer ri, final Integer rt, final Integer of, final Integer oi, final Integer ot, final Integer sf, final Integer si, final Integer st, final Integer sa) {
        int highest = 0;

        if (rf != null && rf > highest) {
            highest = rf;
        }
        if (ri != null && ri > highest) {
            highest = ri;
        }
        if (rt != null && rt > highest) {
            highest = rt;
        }
        if (of != null && of > highest) {
            highest = of;
        }
        if (oi != null && oi > highest) {
            highest = oi;
        }
        if (ot != null && ot > highest) {
            highest = ot;
        }
		if (sf != null && sf > highest) {
			highest = sf;
		}
		if (si != null && si > highest) {
			highest = si;
		}
		if (st != null && st > highest) {
			highest = st;
		}
		if (sa != null && sa > highest) {
			highest = sa;
		}

        return highest;
    }

    public ThreatAssessmentResponse createResponse(final ThreatAssessment threatAssessment, final ThreatCatalogThreat threatCatalogThreat, final CustomThreat customThreat) {
        final ThreatAssessmentResponse response = new ThreatAssessmentResponse();
        if (customThreat != null) {
            response.setName(StringUtils.truncate(customThreat.getDescription(), 255));
        } else if (threatCatalogThreat != null) {
            response.setName(StringUtils.truncate(threatCatalogThreat.getDescription(), 255));
        }
        response.setMethod(ThreatMethod.NONE);
        response.setThreatAssessment(threatAssessment);
        response.setCustomThreat(customThreat);
        response.setThreatCatalogThreat(threatCatalogThreat);
        threatAssessment.getThreatAssessmentResponses().add(response);
        return threatAssessmentResponseDao.save(response);
    }

	/**
	 * The answer to a threat from one of the selected catalogs. It is created the first time a value is set.
	 */
	public ThreatAssessmentResponse findOrCreateCatalogResponse(final ThreatAssessment assessment, final String threatIdentifier) {
		final ThreatCatalogThreat threat = assessment.getThreatCatalogs().stream()
				.flatMap(catalog -> catalog.getThreats().stream())
				.filter(candidate -> candidate.getIdentifier().equals(threatIdentifier))
				.findAny()
				.orElseThrow(() -> new ThreatNotFoundException(ThreatDatabaseType.CATALOG, threatIdentifier));
		return responsesOf(assessment).stream()
				.filter(response -> response.getThreatCatalogThreat() != null
						&& response.getThreatCatalogThreat().getIdentifier().equals(threat.getIdentifier()))
				.findAny()
				.orElseGet(() -> createResponse(assessment, threat, null));
	}

	/**
	 * The answer to one of the custom threats of the risk assessment. It is created the first time a value is set.
	 */
	public ThreatAssessmentResponse findOrCreateCustomResponse(final ThreatAssessment assessment, final Long threatId) {
		final CustomThreat threat = assessment.getCustomThreats().stream()
				.filter(candidate -> Objects.equals(candidate.getId(), threatId))
				.findAny()
				.orElseThrow(() -> new ThreatNotFoundException(ThreatDatabaseType.CUSTOM, String.valueOf(threatId)));
		return responsesOf(assessment).stream()
				.filter(response -> response.getCustomThreat() != null && Objects.equals(response.getCustomThreat().getId(), threat.getId()))
				.findAny()
				.orElseGet(() -> createResponse(assessment, null, threat));
	}

	private List<ThreatAssessmentResponse> responsesOf(final ThreatAssessment assessment) {
		if (assessment.getThreatAssessmentResponses() == null) {
			assessment.setThreatAssessmentResponses(new ArrayList<>());
		}
		return assessment.getThreatAssessmentResponses();
	}

	/**
	 * A threat that is not relevant has no probability and no consequences.
	 */
	public void setNotRelevant(final ThreatAssessmentResponse response, final boolean notRelevant) {
		response.setNotRelevant(notRelevant);
		if (notRelevant) {
			response.setProbability(null);
			response.setConfidentialityRegistered(null);
			response.setIntegrityRegistered(null);
			response.setAvailabilityRegistered(null);
			response.setConfidentialityOrganisation(null);
			response.setIntegrityOrganisation(null);
			response.setAvailabilityOrganisation(null);
			response.setConfidentialitySociety(null);
			response.setIntegritySociety(null);
			response.setAvailabilitySociety(null);
			response.setAuthenticitySociety(null);
		}
	}

	/**
	 * Accepting a threat or doing nothing about it leaves no residual risk to assess.
	 */
	public void setMethod(final ThreatAssessmentResponse response, final ThreatMethod method) {
		response.setMethod(method);
		if (method == ThreatMethod.NONE || method == ThreatMethod.ACCEPT) {
			response.setResidualRiskProbability(null);
			response.setResidualRiskConsequence(null);
		}
	}

	/**
	 * Saves the risk assessment after its answers have changed, calculates the overall assessment again and tells the
	 * rest of the application.
	 */
	@Transactional
	public void saveAndRecalculate(final ThreatAssessment assessment) {
		final ThreatAssessment saved = save(assessment);
		setThreatAssessmentColor(saved);
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(saved.getId()).build());
	}

	/**
	 * Sets the precautions of a threat to exactly these. The assets of the risk assessment get the precautions too, but
	 * never lose one because the threat did.
	 */
	@Transactional
	public void setPrecautions(final ThreatAssessment assessment, final ThreatAssessmentResponse response, final Collection<Precaution> precautions) {
		final Set<Long> wantedIds = precautions.stream().map(Precaution::getId).collect(Collectors.toSet());
		final List<Relation> existing = relationService.findRelatedToWithType(response, RelationType.PRECAUTION);
		precautions.forEach(precaution -> relationService.addRelation(precaution, response));
		relationService.deleteAll(existing.stream()
				.filter(relation -> !wantedIds.contains(precautionIdOf(relation)))
				.toList());

		relationService.findRelatedToWithType(assessment, RelationType.ASSET).stream()
				.map(relation -> relation.getRelationAType() == RelationType.ASSET ? relation.getRelationAId() : relation.getRelationBId())
				.map(assetDao::findById)
				.flatMap(Optional::stream)
				.filter(asset -> !asset.isDeleted())
				.forEach(asset -> precautions.forEach(precaution -> relationService.addRelation(precaution, asset)));
	}

	private static Long precautionIdOf(final Relation relation) {
		return relation.getRelationAType() == RelationType.PRECAUTION ? relation.getRelationAId() : relation.getRelationBId();
	}

	/**
	 * Deletes a custom threat together with its answer and the relations of the answer.
	 */
	@Transactional
	public void deleteCustomThreat(final ThreatAssessment assessment, final CustomThreat customThreat) {
		final List<ThreatAssessmentResponse> responses = responsesOf(assessment).stream()
				.filter(response -> response.getCustomThreat() != null && Objects.equals(response.getCustomThreat().getId(), customThreat.getId()))
				.toList();
		for (final ThreatAssessmentResponse response : responses) {
			relationService.deleteRelatedTo(response.getId());
			assessment.getThreatAssessmentResponses().remove(response);
			threatAssessmentResponseDao.delete(response);
		}
		// The answers refer to the custom threat, so they have to be gone before it is
		threatAssessmentResponseDao.flush();
		assessment.getCustomThreats().remove(customThreat);
		saveAndRecalculate(assessment);
	}

	public void inheritRisk(final ThreatAssessment savedThreatAssesment, final List<Asset> assets) {
		final RiskDTO riskDTO = calculateRiskFromRegisters(assets.stream().map(Relatable::getId).collect(Collectors.toList()));
		if (savedThreatAssesment.isRegistered()) {
			savedThreatAssesment.setInheritedConfidentialityRegistered(riskDTO.getRf());
			savedThreatAssesment.setInheritedIntegrityRegistered(riskDTO.getRi());
			savedThreatAssesment.setInheritedAvailabilityRegistered(riskDTO.getRt());
		}
		if (savedThreatAssesment.isOrganisation()) {
			savedThreatAssesment.setInheritedConfidentialityOrganisation(riskDTO.getOf());
			savedThreatAssesment.setInheritedIntegrityOrganisation(riskDTO.getOi());
			savedThreatAssesment.setInheritedAvailabilityOrganisation(riskDTO.getOt());
		}
		if (savedThreatAssesment.isSociety()) {
			savedThreatAssesment.setInheritedConfidentialitySociety(riskDTO.getSf());
			savedThreatAssesment.setInheritedIntegritySociety(riskDTO.getSi());
			savedThreatAssesment.setInheritedAvailabilitySociety(riskDTO.getSt());

			if (savedThreatAssesment.isAuthenticity()) {
				savedThreatAssesment.setInheritedAuthenticitySociety(riskDTO.getSa());
			}
		}

		for (ThreatCatalog threatCatalog : savedThreatAssesment.getThreatCatalogs()) {
			for (final ThreatCatalogThreat threat : threatCatalog.getThreats()) {
				final ThreatAssessmentResponse response = getThreatAssessmentResponse(savedThreatAssesment, threat, riskDTO);
				savedThreatAssesment.getThreatAssessmentResponses().add(response);
			}
		}

		threatAssessmentDao.save(savedThreatAssesment);
	}

	// What a risk assessment is about
	private record Subject(List<Asset> assets, Register register, Supplier supplier) {
	}

	/**
	 * Relates a new risk assessment to what it is about, and takes over the risk of the assets if it inherits.
	 */
	public void relateSubject(final ThreatAssessment assessment, final Collection<Asset> assets, final Register register, final Supplier supplier) {
		assets.forEach(asset -> relationService.addRelation(assessment, asset));
		if (assessment.isInherit() && !assets.isEmpty()) {
			inheritRisk(assessment, new ArrayList<>(assets));
		}
		if (register != null) {
			relationService.addRelation(assessment, register);
		}
		if (supplier != null) {
			relationService.addRelation(assessment, supplier);
		}
	}

	/**
	 * Makes the risk assessment about exactly this. Only the relations of the kind its type is about are replaced, so other
	 * relations are left alone, such as its controls and documents, and an asset that is related to a register assessment.
	 */
	public void replaceSubject(final ThreatAssessment assessment, final ThreatAssessmentType type, final Collection<Asset> assets, final Register register, final Supplier supplier) {
		switch (type) {
			case ASSET -> replaceRelations(assessment, RelationType.ASSET, assets);
			case REGISTER -> replaceRelations(assessment, RelationType.REGISTER, register == null ? List.of() : List.of(register));
			case SUPPLIER -> replaceRelations(assessment, RelationType.SUPPLIER, supplier == null ? List.of() : List.of(supplier));
			default -> {
			}
		}
	}

	/**
	 * Like {@link #relateSubject}, for the IDs the user interface sends. Only what the type asks for is related, and an ID
	 * that is missing relates nothing, so callers that require it validate it first, see {@link #validateRiskType}.
	 */
	public void relateSubjectOfType(final ThreatAssessment assessment, final ThreatAssessmentType type, final Set<Long> assetIds, final Long registerId, final Long supplierId) {
		final Subject subject = subjectOfType(type, assetIds, registerId, supplierId);
		relateSubject(assessment, subject.assets(), subject.register(), subject.supplier());
	}

	/**
	 * Like {@link #replaceSubject}, for the IDs the user interface sends.
	 */
	public void replaceSubjectOfType(final ThreatAssessment assessment, final ThreatAssessmentType type, final Set<Long> assetIds, final Long registerId, final Long supplierId) {
		final Subject subject = subjectOfType(type, assetIds, registerId, supplierId);
		replaceSubject(assessment, type, subject.assets(), subject.register(), subject.supplier());
	}

	private Subject subjectOfType(final ThreatAssessmentType type, final Set<Long> assetIds, final Long registerId, final Long supplierId) {
		final List<Asset> assets = type == ThreatAssessmentType.ASSET && assetIds != null
				? assetDao.findAllByIdInAndDeletedFalse(assetIds)
				: List.of();
		final Register register = type == ThreatAssessmentType.REGISTER && registerId != null
				? registerDao.findById(registerId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en behandlingsaktivitet, når typen behandlingsaktivitet er valgt."))
				: null;
		final Supplier supplier = type == ThreatAssessmentType.SUPPLIER && supplierId != null
				? supplierDao.findById(supplierId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en leverandør, når typen leverandør er valgt."))
				: null;
		return new Subject(assets, register, supplier);
	}

	private void replaceRelations(final ThreatAssessment assessment, final RelationType relationType, final Collection<? extends Relatable> wanted) {
		final Set<Long> wantedIds = wanted.stream().map(Relatable::getId).collect(Collectors.toSet());
		final List<Relation> existing = relationService.findRelatedToWithType(assessment, relationType);
		relationService.deleteAll(existing.stream()
				.filter(relation -> !wantedIds.contains(relatedIdOf(relation, relationType)))
				.toList());
		final Set<Long> existingIds = existing.stream().map(relation -> relatedIdOf(relation, relationType)).collect(Collectors.toSet());
		wanted.stream()
				.filter(relatable -> !existingIds.contains(relatable.getId()))
				.forEach(relatable -> relationService.addRelation(assessment, relatable));
	}

	private static Long relatedIdOf(final Relation relation, final RelationType relationType) {
		return relation.getRelationAType() == relationType ? relation.getRelationAId() : relation.getRelationBId();
	}

	private static ThreatAssessmentResponse getThreatAssessmentResponse(ThreatAssessment savedThreatAssesment, ThreatCatalogThreat threat, RiskDTO riskDTO) {
		final ThreatAssessmentResponse response = new ThreatAssessmentResponse();
		response.setName(threat.getDescription());
		if (savedThreatAssesment.isRegistered()) {
			response.setConfidentialityRegistered(riskDTO.getRf());
			response.setIntegrityRegistered(riskDTO.getRi());
			response.setAvailabilityRegistered(riskDTO.getRt());
		}
		if (savedThreatAssesment.isOrganisation()) {
			response.setConfidentialityOrganisation(riskDTO.getOf());
			response.setIntegrityOrganisation(riskDTO.getOi());
			response.setAvailabilityOrganisation(riskDTO.getOt());
		}
		if (savedThreatAssesment.isSociety()) {
			response.setConfidentialitySociety(riskDTO.getSf());
			response.setIntegritySociety(riskDTO.getSi());
			response.setAvailabilitySociety(riskDTO.getSt());

			if (savedThreatAssesment.isAuthenticity()) {
				response.setAuthenticitySociety(riskDTO.getSa());
			}
		}

		response.setMethod(ThreatMethod.NONE);
		response.setThreatCatalogThreat(threat);
		response.setThreatAssessment(savedThreatAssesment);
		return response;
	}

	public void handleThreatCatalogChanges(ThreatAssessment assessment, List<ThreatCatalog> newCatalogs) {
		if (newCatalogs == null) {
			newCatalogs = new ArrayList<>();
		}

		List<ThreatCatalog> currentCatalogs = assessment.getThreatCatalogs();
		if (currentCatalogs == null) {
			assessment.setThreatCatalogs(newCatalogs);
			return;
		}

		Set<String> newCatalogIds = newCatalogs.stream()
				.map(ThreatCatalog::getIdentifier)
				.collect(Collectors.toSet());

		Set<String> catalogIdsToRemove = currentCatalogs.stream()
				.map(ThreatCatalog::getIdentifier)
				.filter(id -> !newCatalogIds.contains(id))
				.collect(Collectors.toSet());

		// remove catalogs and responses
		if (!catalogIdsToRemove.isEmpty()) {
			log.warn("Fravalgte trusselskataloger {} på risikovurdering {} - sletter {} besvarelser",
					catalogIdsToRemove, assessment.getId(),
					threatAssessmentResponseDao.countResponsesByAssessmentAndCatalogIdentifiers(assessment.getId(), catalogIdsToRemove));
			threatAssessmentResponseDao.deleteResponsesByAssessmentAndCatalogIdentifiers(
					assessment.getId(), catalogIdsToRemove);
			currentCatalogs.removeIf(catalog -> catalogIdsToRemove.contains(catalog.getIdentifier()));
		}

		// add new catalogs
		Set<String> currentCatalogIds = currentCatalogs.stream()
				.map(ThreatCatalog::getIdentifier)
				.collect(Collectors.toSet());

		newCatalogs.stream()
				.filter(catalog -> !currentCatalogIds.contains(catalog.getIdentifier()))
				.forEach(currentCatalogs::add);
	}

    public byte[] getThreatAssessmentPdf(ThreatAssessment threatAssessment) throws IOException {
        var html = getThreatAssessmentHtml(threatAssessment);
        return convertHtmlToPdf(html);
    }

	/** The asset filters only exist on assets, so assessments of other types pass through untouched. */
	public List<ThreatAssessment> filterByAssetCriteria(List<ThreatAssessment> assessments, List<Criticality> criticalities, boolean sociallyCriticalOnly, List<String> departmentUuids) {
		final boolean criticalitiesActive = criticalities != null && !criticalities.isEmpty();
		final boolean departmentsActive = departmentUuids != null && !departmentUuids.isEmpty();
		if (!criticalitiesActive && !sociallyCriticalOnly && !departmentsActive) {
			return assessments;
		}
		// inactive filters get a placeholder value since empty IN-lists cannot be bound
		final Set<Long> matching = threatAssessmentDao.findIdsForAssetsFiltered(
				criticalitiesActive, criticalitiesActive ? criticalities : List.of(Criticality.CRITICAL),
				sociallyCriticalOnly,
				departmentsActive, departmentsActive ? departmentUuids : List.of("-"));
		return assessments.stream()
				.filter(a -> a.getThreatAssessmentType() != ThreatAssessmentType.ASSET || matching.contains(a.getId()))
				.toList();
	}

	public List<ThreatAssessment> findByTypeInAndNotDeleted(List<ThreatAssessmentType> types) {
		return threatAssessmentDao.findByDeletedFalseAndThreatAssessmentTypeIn(types);
	}

	public record registeredDataCategory (String title, List<String> types) {}
    private String getThreatAssessmentHtml(ThreatAssessment threatAssessment) {
        final List<Relatable> relations = relationService.findAllRelatedTo(threatAssessment);
        List<Task> riskAssessmentTasks = relations.stream().filter(t -> t.getRelationType() == RelationType.TASK)
            .map(Task.class::cast)
            .collect(Collectors.toList());
        List<Task> otherTasks = new ArrayList<>();
        Asset riskAsset = null;
        Register riskRegister = null;
        final List<Long> riskAssessmentTasksIds = riskAssessmentTasks.stream().map(Relatable::getId).toList();
        if (ThreatAssessmentType.ASSET == threatAssessment.getThreatAssessmentType()) {
            final Optional<Asset> asset = relations.stream().filter(r -> r.getRelationType() == RelationType.ASSET)
                .map(Asset.class::cast)
                .findFirst();
            if (asset.isPresent()) {
                riskAsset = asset.get();
                otherTasks = relationService.findAllRelatedTo(riskAsset).stream()
                    .filter(related -> related.getRelationType() == RelationType.TASK)
                    .filter(related -> !riskAssessmentTasksIds.contains(related.getId()))
                    .map(Task.class::cast)
                    .filter(t -> !taskService.isTaskDone(t))
                    .collect(Collectors.toList());
            }
        } else if (ThreatAssessmentType.REGISTER == threatAssessment.getThreatAssessmentType()) {
            final Optional<Register> register = relations.stream().filter(r -> r.getRelationType() == RelationType.REGISTER)
                .map(Register.class::cast)
                .findFirst();
            if (register.isPresent()) {
                riskRegister = register.get();
                otherTasks = relationService.findAllRelatedTo(riskRegister).stream()
                    .filter(related -> related.getRelationType() == RelationType.TASK)
                    .filter(related -> !riskAssessmentTasksIds.contains(related.getId()))
                    .map(Task.class::cast)
                    .filter(t -> !taskService.isTaskDone(t))
                    .collect(Collectors.toList());
            }
        }
		var context = new Context();
        context.setVariable("title", threatAssessment.getName());
        context.setVariable("comment", getComment(threatAssessment.getComment()));
        context.setVariable("subHeader", getSubHeading(threatAssessment, riskAsset, riskRegister));
        context.setVariable("present", getPresent(threatAssessment));
        context.setVariable("criticality", getCriticality(riskAsset, riskRegister));

        // asset / register info
        context = addGeneralInfoToContext(context, riskAsset, riskRegister);

        // risk profile
        context.setVariable("reversedScale", scaleService.getConsequenceScale().keySet().stream().sorted(Collections.reverseOrder()).collect(Collectors.toList()));
        List<RiskProfileDTO> riskProfiles = buildRiskProfileDTOs(threatAssessment);
        context.setVariable("riskProfiles", riskProfiles);
        final Map<String, String> colorMap = scaleService.getScaleRiskScoreColorMap();
        context.setVariable("riskScoreColorMap", scaleService.getScaleRiskScoreColorMap());
        context.setVariable("riskProfilesValueMap", buildRiskProfileValueMap(riskProfiles));
        context.setVariable("riskProfilesValueMapAfter", buildRiskProfileValueMapAfter(riskProfiles));

        // scale explainers
        final ScaleService.ScaleSetting scaleExplainers = ScaleService.scaleSettingsForType(scaleService.getScaleType());
        context.setVariable("probabilityScore", scaleExplainers.getProbabilityScore());
        context.setVariable("consequenceNumber", scaleExplainers.getConsequenceNumber());
        context.setVariable("riskScore", scaleExplainers.getRiskScore());

        // threat list
        Map<String, List<ThreatDTO>> threatList = buildThreatList(threatAssessment);
        context.setVariable("threatsForPDF", buildThreatsForPDF(threatList, riskProfiles, colorMap));
        context.setVariable("showFullMeasureDescription", settingsService.getBoolean(Constants.RISK_ASSESSMENT_SHOW_FULL_MEASURE_DESCRIPTION, true));

        // taskLists
        context.setVariable("tasksForPDF", buildTasks(riskAssessmentTasks));
        context.setVariable("otherTasksForPDF", buildTasks(otherTasks));

		// risk areas
		context.setVariable("areas", buildRiskAreas(threatAssessment));

        return templateEngine.process("reports/risk_view_pdf", context);
    }

	private Set<String> buildRiskAreas(ThreatAssessment threatAssessment) {
		Set<String> result = new HashSet<>();
		if (threatAssessment.isOrganisation()) {
			result.add("Organisationen");
		}
		if (threatAssessment.isRegistered()) {
			result.add("Den registrerede");
		}
		if (threatAssessment.isSociety()) {
			result.add("Samfundet");
		}
		return result;
	}

	public record PrecautionDTO (String name, String description) {}
    private List<PrecautionDTO> buildPrecautions (List<Precaution> precautions) {
        return precautions.stream().map(precaution ->
                new PrecautionDTO(precaution.getName(), precaution  .getDescription()))
            .toList();
    }

    private Context addGeneralInfoToContext (Context context, Asset riskAsset, Register riskRegister) {
        if (riskAsset != null) {
			context.setVariable("customSystemOwnerInput", settingsService.findBySettingKey(KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME).getSettingValue());
			context.setVariable("customSystemResponsibleInput", settingsService.findBySettingKey(KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME).getSettingValue());
			context.setVariable("customSystemOperationResponsibleInput", settingsService.findBySettingKey(KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME).getSettingValue());
            context.setVariable("systemType", riskAsset.getAssetType().getCaption());
			String systemOwners = riskAsset.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", "));
            context.setVariable("systemOwners", systemOwners.isBlank() ? "Ikke udfyldt" : systemOwners);
			context.setVariable("assetDescription", StringUtils.isNotBlank(riskAsset.getDescription()) ? riskAsset.getDescription() : "Ikke angivet");
			if (riskAsset.getSupplier() != null) {
				context.setVariable("supplier", riskAsset.getSupplier().getName());
				String supplierDescription = HtmlToPlainText.convert(riskAsset.getSupplier().getDescription());
				context.setVariable("supplierDescription", supplierDescription != null ? supplierDescription : "Ikke angivet");
			}
            context.setVariable("systemResponsible", riskAsset.getManagers().stream().map(User::getName).collect(Collectors.joining(", ")));
            context.setVariable("operationResponsible", riskAsset.getOperationResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", ")));
            context.setVariable("deletionProcedureCreated", riskAsset.getDataProcessing().getDeletionProcedure() != null ? riskAsset.getDataProcessing().getDeletionProcedure().getMessage() : "Ikke udfyldt");
            context.setVariable("deletionProcedureLink", riskAsset.getDataProcessing().getDeletionProcedureLink());
            context.setVariable("sociallyCritical", riskAsset.isSociallyCritical());
			context.setVariable("userManagementProcedureCreated", nullSafe(() -> riskAsset.getDataProcessing().getManagementProcedure().getMessage(), "Ikke udfyldt"));
			context.setVariable("userManagementProcedureLink", nullSafe(() -> riskAsset.getDataProcessing().getUserManagementProcedureLink()));
			context.setVariable("loggingProcedureCreated", nullSafe(() -> riskAsset.getDataProcessing().getLoggingProcedure().getMessage(), "Ikke udfyldt"));
			context.setVariable("loggingProcedureLink", nullSafe(() -> riskAsset.getDataProcessing().getLoggingProcedureLink()));
            String dataAccessPersons = riskAsset.getDataProcessing().getAccessWhoIdentifiers().stream()
                .map(identifier ->
                {
                    Optional<ChoiceValue> value = choiceService.getValue(identifier);
                    if (value.isPresent()) {
                        return value.get().getCaption();
                    }
                    return "Ikke udfyldt";
                }).collect(Collectors.joining(", "));
            context.setVariable("dataAccessPersons", dataAccessPersons.isBlank() ? "Ikke udfyldt" : dataAccessPersons );

            var accessCount = choiceService.getValue(riskAsset.getDataProcessing().getAccessCountIdentifier());
            context.setVariable("dataAccessCount",  accessCount.isPresent() ? accessCount.get().getCaption() : "0");
            var registeredCategories = riskAsset .getDataProcessing().getRegisteredCategories();
            context.setVariable("dataCategories", registeredCategories.stream().map(cat ->
                {
                    Optional<ChoiceValue> title = choiceService.getValue(cat.getPersonCategoriesRegisteredIdentifier());
                    List<String> types = cat.getPersonCategoriesInformationIdentifiers().stream().map(type -> choiceService.getValue(type).map(v -> v.getCaption()).orElse(null))
                        .filter(Objects::nonNull)
                        .toList();
					return title.map(choiceValue -> new registeredDataCategory(choiceValue.getCaption(), types)).orElse(null);
				})
                .filter(Objects::nonNull)
                .toList());
        }

        if (riskRegister != null) {
			context.setVariable("purpose", StringUtils.isNotBlank(riskRegister.getPurpose()) ? riskRegister.getPurpose() : "Ikke angivet");
			context.setVariable("systemType", "Fortegnelse");
            String systemOwners = riskRegister.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", "));
            context.setVariable("systemOwners", systemOwners.isBlank() ? "Ikke udfyldt" : systemOwners);
            context.setVariable("deletionProcedureCreated", riskRegister.getDataProcessing().getDeletionProcedure() != null ? riskRegister.getDataProcessing().getDeletionProcedure().getMessage() : "Ikke udfyldt");
            context.setVariable("deletionProcedureLink", riskRegister.getDataProcessing().getDeletionProcedureLink());
			context.setVariable("userManagementProcedureCreated", nullSafe(() -> riskRegister.getDataProcessing().getManagementProcedure().getMessage(), "Ikke udfyldt"));
			context.setVariable("userManagementProcedureLink", nullSafe(() -> riskRegister.getDataProcessing().getUserManagementProcedureLink()));
			context.setVariable("loggingProcedureCreated", nullSafe(() -> riskRegister.getDataProcessing().getLoggingProcedure().getMessage(), "Ikke udfyldt"));
			context.setVariable("loggingProcedureLink", nullSafe(() -> riskRegister.getDataProcessing().getLoggingProcedureLink()));
            String dataAccessPersons = riskRegister.getDataProcessing().getAccessWhoIdentifiers().stream()
                .map(identifier ->
                {
                    Optional<ChoiceValue> value = choiceService.getValue(identifier);
                    if (value.isPresent()) {
                        return value.get().getCaption();
                    }
                    return "Ikke udfyldt";
                }).collect(Collectors.joining(", "));
            context.setVariable("dataAccessPersons", dataAccessPersons.isBlank() ? "Ikke udfyldt" : dataAccessPersons );
            var accessCount = choiceService.getValue(riskRegister.getDataProcessing().getAccessCountIdentifier());
            context.setVariable("dataAccessCount",  accessCount.isPresent() ? accessCount.get().getCaption() : "");
            var registeredCategories = riskRegister.getDataProcessing().getRegisteredCategories();
            context.setVariable("dataCategories", registeredCategories.stream().map(cat ->
                {
                    Optional<ChoiceValue> title = choiceService.getValue(cat.getPersonCategoriesRegisteredIdentifier());
                    List<String> types = cat.getPersonCategoriesInformationIdentifiers().stream().map(type -> Objects.requireNonNull(choiceService.getValue(type).orElse(null)).getCaption())
                        .filter(Objects::nonNull)
                        .toList();
                    return title.map(choiceValue -> new registeredDataCategory(choiceValue.getCaption(), types)).orElse(null);
                })
                .filter(Objects::isNull)
                .toList());
        }
        return context;
    }


    private Map<String,String> buildRiskProfileValueMap(List<RiskProfileDTO> riskProfiles) {
        Map<String,String> result = new HashMap<>();
        for (RiskProfileDTO riskProfile : riskProfiles) {
            String key = riskProfile.getConsequence() + "," + riskProfile.getProbability();
            if (result.containsKey(key)) {
                result.compute(key, (k, current) -> current + ", " + (riskProfile.getIndex() + 1));
            } else {
                result.put(key, Integer.toString(riskProfile.getIndex() + 1));
            }
        }
        return result;
    }

    private Map<String,String> buildRiskProfileValueMapAfter(List<RiskProfileDTO> riskProfiles) {
        Map<String,String> result = new HashMap<>();
        for (RiskProfileDTO riskProfile : riskProfiles) {
            if (riskProfile.getResidualConsequence() != -1 && riskProfile.getResidualProbability() != -1) {
                String key = riskProfile.getResidualConsequence() + "," + riskProfile.getResidualProbability();
                if (result.containsKey(key)) {
                    result.compute(key, (k, current) -> current + ", " + (riskProfile.getIndex() + 1) + "*");
                } else {
                    result.put(key, (riskProfile.getIndex() + 1) + "*");
                }
            } else {
                String key = riskProfile.getConsequence() + "," + riskProfile.getProbability();
                if (result.containsKey(key)) {
                    result.compute(key, (k, current) -> current + ", " + (riskProfile.getIndex() + 1));
                } else {
                    result.put(key, Integer.toString(riskProfile.getIndex() + 1));
                }
            }
        }
        return result;
    }

    record TaskPDFDTO(String name, String description, String taskType, String startDate, String nextDeadline, String responsible, String department) {}
    private List<TaskPDFDTO> buildTasks(List<Task> riskAssessmentTasks) {
        List<TaskPDFDTO> result = new ArrayList<>();
        riskAssessmentTasks.forEach(
            task -> {
                result.add(new TaskPDFDTO(
                    task.getName(),
                    task.getDescription(),
                    task.getTaskType().getMessage(),
                    nullSafe(() -> DK_DATE_FORMATTER.format(task.getStartDate())),
                    DK_DATE_FORMATTER.format(task.getNextDeadline()),
                    nullSafe(() -> task.getResponsibleUsers().stream()
							.map(User::getName)
							.collect(Collectors.joining(", "))),
                    nullSafe(() -> task.getResponsibleOu().getName())
                ));
            }
        );
        return result;
    }

    record RiskCalculationDTO(int probability, int consequence, String consequenceBreakdown, int score, String color) {}
    record ThreatPDFDTO(int index,
                        String threatType,
                        String threat,
                        RiskCalculationDTO initialRisk,
                        String problem,
                        String additionalMeasures,
                        String method,
                        String elaboration,
                        List<PrecautionDTO> linkedPrecautions,
                        RiskCalculationDTO residualRisk,
						Boolean relevant
    ) {}
    private List<ThreatPDFDTO> buildThreatsForPDF(Map<String, List<ThreatDTO>> threatList, List<RiskProfileDTO> riskProfiles, Map<String, String> colorMap) {
        List<ThreatPDFDTO> result = new ArrayList<>();
        threatList.forEach((threatType, threats) -> {
            threats.forEach(t -> {
                final RiskProfileDTO profile = riskProfiles.stream()
                    .filter(rp -> rp.getIndex() == t.getIndex())
                    .findFirst().orElse(null);
				if (profile != null) {
                    final String color = colorMap.get(profile.getConsequence() + "," + profile.getProbability());
                    final int score = profile.getProbability() * profile.getConsequence();
                    final String residualColor = colorMap.get(profile.getResidualConsequence() + "," + profile.getResidualProbability());
                    final int residualScore = profile.getResidualProbability() * profile.getResidualConsequence();
                    result.add(new ThreatPDFDTO(
                    t.getIndex() + 1,
                        threatType,
                        t.getThreat(),
                        new RiskCalculationDTO(
                            profile.getProbability(),
                            profile.getConsequence(),
                            profile.getConsequenceBreakdown(),
                            score,
                            color),
                        t.getProblem(),
                        t.getAdditionalMeasures(),
                        t.getMethod() != null ? t.getMethod().getMessage() : "",
                        t.getElaboration(),
                        buildPrecautions(t.getRelatedPrecautions()
                            .stream()
                            .map(Precaution.class::cast)
                            .toList() ),
                        new RiskCalculationDTO(
                            profile.getResidualProbability(),
                            profile.getResidualConsequence(),
                            null,
                            residualScore,
                            residualColor),
							true
                    ));
                }
				else {
					result.add(new ThreatPDFDTO(
							t.getIndex() + 1, t.getType(), null, null, null, null, null, null, buildPrecautions(t.getRelatedPrecautions()
							.stream()
							.map(Precaution.class::cast)
							.toList() ), null, false
					));
				}
            });
        });
        return result;
    }

    private String getCriticality(final Asset asset, final Register register) {
        StringBuilder stringBuilder = new StringBuilder();
        if (asset != null) {
            stringBuilder.append("<p>");
            stringBuilder.append("Systemet er: ");
            stringBuilder.append(asset.getCriticality() != null ? asset.getCriticality().getMessage() : "Ikke udfyldt");
            stringBuilder.append("</p>");
            stringBuilder.append("<p>");
            stringBuilder.append("Nødplan: ");
            stringBuilder.append(asset.getEmergencyPlanLink() != null ? asset.getEmergencyPlanLink() : "Ikke udfyldt");
            stringBuilder.append("</p>");
        } else if (register != null) {
            stringBuilder.append("<p>");
            stringBuilder.append("Behandlingsaktiviteten er: ");
            stringBuilder.append(register.getCriticality() != null ? register.getCriticality().getMessage() : "Ikke udfyldt");
            stringBuilder.append("</p>");
            stringBuilder.append("<p>");
            stringBuilder.append("Nødplan: ");
            stringBuilder.append(register.getEmergencyPlanLink() != null ? register.getEmergencyPlanLink() : "Ikke udfyldt");
            stringBuilder.append("</p>");
        }
        return stringBuilder.toString();
    }

	private String getComment(final String comment) {
		if (comment == null || comment.isBlank()) {
			return null;
		}
		return StringEscapeUtils.escapeHtml4(comment).replace("\n", "<br/>");
	}

    private String getPresent(final ThreatAssessment threatAssessment) {
        if (threatAssessment.getPresentAtMeeting() == null || threatAssessment.getPresentAtMeeting().isEmpty()) {
            return null;
        }
        return threatAssessment.getPresentAtMeeting().stream().map(User::getName).collect(Collectors.joining(", "));
    }

    private String getSubHeading(final ThreatAssessment threatAssessment, final Asset asset, final Register register) {
        if (asset != null && asset.getResponsibleUsers() != null && !asset.getResponsibleUsers().isEmpty()) {

            return "Systemejere: " + asset.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", "));
        } else if (register != null && register.getResponsibleUsers() != null && !register.getResponsibleUsers().isEmpty()) {
            return "Behandlingsansvarlige: " + register.getResponsibleUsers().stream().map(User::getName).collect(Collectors.joining(", "));
        }
        if (threatAssessment.getResponsibleUser() != null) {
            return "Risikoejer: " + threatAssessment.getResponsibleUser().getName();
        }
        return "Risikoejer ikke udfyldt";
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

	public List<ThreatAssessment> getByIds (List<Long> ids) {
		return threatAssessmentDao.findAllById(ids);
	}

	// Helper methods for createTask endpoint
	@Transactional
	public void handleTaskRiskAssociation(Task savedTask, Long riskId, Long riskCustomId, String riskCatalogIdentifier) {
		final ThreatAssessment threatAssessment = findById(riskId)
				.orElseThrow(() -> new IllegalArgumentException("Relateret risikovurdering ikke fundet"));

		associateTaskWithThreatAssessmentAssets(savedTask, threatAssessment);
		handleSpecificThreatAssociation(savedTask, threatAssessment, riskCustomId, riskCatalogIdentifier);
		relationService.addRelation(savedTask, threatAssessment);
	}

	private void associateTaskWithThreatAssessmentAssets(Task savedTask, ThreatAssessment threatAssessment) {
		if (threatAssessment.getThreatAssessmentType().equals(ThreatAssessmentType.ASSET)) {
			final List<Relatable> relatedAssets = relationService.findAllRelatedTo(threatAssessment).stream()
					.filter(t -> t.getRelationType().equals(RelationType.ASSET)).toList();
			taskService.addRelations(savedTask, relatedAssets);
		}
		else if (threatAssessment.getThreatAssessmentType().equals(ThreatAssessmentType.REGISTER)) {
			final List<Relatable> relatedRegisters = relationService.findAllRelatedTo(threatAssessment).stream()
					.filter(t -> t.getRelationType().equals(RelationType.REGISTER)).toList();
			taskService.addRelations(savedTask, relatedRegisters);
		}
	}

	private void handleSpecificThreatAssociation(Task savedTask, ThreatAssessment threatAssessment, Long riskCustomId, String riskCatalogIdentifier) {
		if (riskCustomId != null && riskCustomId != 0) {
			handleCustomThreatAssociation(savedTask, threatAssessment, riskCustomId);
		} else if (riskCatalogIdentifier != null && !riskCatalogIdentifier.isBlank()) {
			handleCatalogThreatAssociation(savedTask, threatAssessment, riskCatalogIdentifier);
		}
	}

	private void handleCustomThreatAssociation(Task savedTask, ThreatAssessment threatAssessment, Long riskCustomId) {
		final CustomThreat threat = threatAssessment.getCustomThreats().stream()
				.filter(t -> t.getId().equals(riskCustomId))
				.findAny()
				.orElseThrow(() -> new IllegalArgumentException("Relateret brugerdefineret trussel med id: " + riskCustomId + " ikke fundet"));

		ThreatAssessmentResponse response = threatAssessment.getThreatAssessmentResponses().stream()
				.filter(r -> r.getCustomThreat() != null && r.getCustomThreat().getId().equals(riskCustomId))
				.findAny().orElse(null);

		if (response == null) {
			response = createResponse(threatAssessment, null, threat);
			threatAssessmentDao.save(threatAssessment);
		}

		relationService.addRelation(savedTask, response);
	}

	private void handleCatalogThreatAssociation(Task savedTask, ThreatAssessment threatAssessment, String riskCatalogIdentifier) {
		final ThreatCatalogThreat threat = threatAssessment.getThreatCatalogs().stream()
				.flatMap(catalog -> catalog.getThreats().stream())
				.filter(t -> t.getIdentifier().equals(riskCatalogIdentifier))
				.findAny()
				.orElseThrow(() -> new IllegalArgumentException("Relateret trussel med identifikator: " + riskCatalogIdentifier + " ikke fundet"));

		ThreatAssessmentResponse response = threatAssessment.getThreatAssessmentResponses().stream()
				.filter(r -> r.getThreatCatalogThreat() != null &&
						r.getThreatCatalogThreat().getIdentifier().equals(riskCatalogIdentifier))
				.findAny().orElse(null);

		if (response == null) {
			response = createResponse(threatAssessment, threat, null);
			threatAssessmentDao.save(threatAssessment);
		}

		relationService.addRelation(savedTask, response);
	}

	public Page<RiskGrid> getRisks(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		Page<RiskGrid> risks = null;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			// Logged-in user can see all
			risks = riskGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, RiskGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					RiskGrid.class
			);
		}
		else {
			// Logged-in user can see only own
			risks = riskGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, RiskGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					RiskGrid.class
			);
		}
		return risks;
	}

	public List<RiskGrid> findByIds(List<Long> ids, User user) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		// Fetch all risk grids by IDs
		List<RiskGrid> riskGrids = riskGridDao.findAllById(ids);

		// Apply security filtering
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return riskGrids;
		} else {
			// User can only read threatAssessments they are responsible for
			return riskGrids.stream()
					.filter(rg -> isAssignedUser(rg, user.getUuid()))
					.toList();
		}
	}

	/**
	 * True if the user is risk owner, signer or system owner/system responsible on a related asset
	 * (mirrors the visibility filter applied by the risk grid for owner-only users)
	 */
	public static boolean isAssignedUser(final RiskGrid riskGrid, final String userUuid) {
		return (riskGrid.getResponsibleUser() != null && riskGrid.getResponsibleUser().getUuid().equals(userUuid))
				|| (riskGrid.getSignerUuid() != null && riskGrid.getSignerUuid().equals(userUuid))
				|| uuidListContains(riskGrid.getResponsibleUserUuids(), userUuid)
				|| uuidListContains(riskGrid.getManagerUuids(), userUuid);
	}

	/**
	 * Matches against the comma-separated uuid list columns (responsible_user_uuids/manager_uuids)
	 * built by GROUP_CONCAT in view_gridjs_assessments
	 */
	private static boolean uuidListContains(final String commaSeparatedUuids, final String userUuid) {
		return commaSeparatedUuids != null
				&& Arrays.stream(commaSeparatedUuids.split(",")).anyMatch(uuid -> uuid.trim().equals(userUuid));
	}

	public void validateRiskType(ThreatAssessment editedAssessment, Set<Long> selectedAssets, Long selectedRegister, Long selectedSupplier) {
		if (editedAssessment.getThreatAssessmentType().equals(ThreatAssessmentType.ASSET) && (selectedAssets == null || selectedAssets.isEmpty())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges et aktiv, når typen aktiv er valgt.");
		}
		if (editedAssessment.getThreatAssessmentType().equals(ThreatAssessmentType.REGISTER) && selectedRegister == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en behandlingsaktivitet, når typen behandlingsaktivitet er valgt.");
		}
		if (editedAssessment.getThreatAssessmentType().equals(ThreatAssessmentType.SUPPLIER) && selectedSupplier == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Der skal vælges en leverandør, når typen leverandør er valgt.");
		}
	}

	public void validateCreateAccess(final ThreatAssessmentType type, final Set<Long> selectedAssets) {
		if (SecurityUtil.isOperationAllowed(Roles.CREATE_ALL)) {
			return;
		}
		if (!SecurityUtil.canCreateAnalysis()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		if (type != ThreatAssessmentType.ASSET || selectedAssets == null || selectedAssets.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		final String userUuid = SecurityUtil.getPrincipalUuid();
		final List<Asset> assets = assetDao.findAllByIdInAndDeletedFalse(selectedAssets);
		final boolean ownsAll = assets.size() == selectedAssets.size() && assets.stream()
				.allMatch(asset ->
						asset.getResponsibleUsers().stream().anyMatch(u -> userUuid.equals(u.getUuid()))
						|| asset.getManagers().stream().anyMatch(u -> userUuid.equals(u.getUuid())));
		if (!ownsAll) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
	}
}
