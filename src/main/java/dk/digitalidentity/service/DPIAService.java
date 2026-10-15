package dk.digitalidentity.service;

import dk.digitalidentity.dao.DPIADao;
import dk.digitalidentity.dao.grid.DPIAGridDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIAResponseSection;
import dk.digitalidentity.model.entity.DPIAResponseSectionAnswer;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DataProtectionImpactAssessmentScreening;
import dk.digitalidentity.model.entity.DataProtectionImpactScreeningAnswer;

import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.DPIAAnswerPlaceholder;
import dk.digitalidentity.model.entity.enums.DPIAScreeningConclusion;
import dk.digitalidentity.model.entity.grid.DPIAGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.model.PlaceholderInfo;
import dk.digitalidentity.service.tag.TagableService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.Strings;
import org.htmlcleaner.BrowserCompactXmlSerializer;
import org.htmlcleaner.CleanerProperties;
import org.htmlcleaner.HtmlCleaner;
import org.htmlcleaner.TagNode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;

@Service
@RequiredArgsConstructor
public class DPIAService implements TagableService<DPIA> {
    private final DPIADao dpiaDao;
	private final DPIAGridDao dpiaGridDao;
    private final AssetService assetService;
    private final DPIATemplateQuestionService dpiaTemplateQuestionService;
    private final DPIAResponseSectionService dpiaResponseSectionService;
    private final DPIAResponseSectionAnswerService dpiaResponseSectionAnswerService;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final RelationService relationService;

	public DPIA find (Long dpiaId) {
        return dpiaDao.findById(dpiaId)
            .orElseThrow();
    }

	public boolean isEditable(final DPIA dpia) {
		return SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) ||
				(SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY) && isResponsibleFor(dpia));
	}

	public boolean isResponsibleFor(DPIA dpia) {
		String userUuid = SecurityUtil.getPrincipalUuid();
		return dpia.getResponsibleUser() != null && Strings.CI.equals(dpia.getResponsibleUser().getUuid(), userUuid)
				|| dpia.getAssets().stream().filter(a -> !a.isDeleted()).anyMatch(assetService::isOwning)
				|| dpia.getDpiaReports().stream().anyMatch(r -> r.getReportApproverUuid() != null && r.getReportApproverUuid().equalsIgnoreCase(userUuid));
	}

	public List<DPIA> findAll() {
		return dpiaDao.findAll();
	}

	public Optional<DPIA> findOptional(final Long dpiaId) {
		return dpiaDao.findById(dpiaId);
	}

	public Page<DPIA> getPaged(final int pageSize, final int page) {
		return dpiaDao.findAll(PageRequest.of(page, pageSize, Sort.by("id")));
	}

	@Transactional
    public DPIA save(DPIA dpia) {
        return dpiaDao.save(dpia);
    }

    @Transactional
    public void delete(Long dpiaId) {
		relationService.deleteRelatedTo(dpiaId);
        dpiaDao.deleteById(dpiaId);
    }

    /**
     * Creates a new DPIA, saving it to the db and returning the saved entity
     * @param assets
     * @param name
     * @return
     */
	@Transactional
    public DPIA create(List<Asset> assets, String name, LocalDate userUpdatedDate, String responsibleUserUuid, String responsibleOuUuid) throws IOException {
        // default dpia creation
        DPIA dpia = new DPIA();

		if (name == null || name.isEmpty()) {
			if (assets.isEmpty()) {
				dpia.setName("Konsekvensanalyse");
			} else {
				dpia.setName(assets.size() > 1 ? "Konsekvensanalyse for " + assets.getFirst().getName() + " med flere" : "Konsekvensanalyse for " + assets.getFirst().getName());
			}
		} else {
        	dpia.setName(name);
		}
        dpia.setAssets(assets);
		dpia.setUserUpdatedDate(userUpdatedDate);

		if (responsibleUserUuid != null) {
			User user = userService.findByUuid(responsibleUserUuid).orElse(null);
			dpia.setResponsibleUser(user);
		}
		if (responsibleOuUuid != null) {
			OrganisationUnit ou = organisationService.get(responsibleOuUuid).orElse(null);
			dpia.setResponsibleOu(ou);
		}

		DataProtectionImpactAssessmentScreening screening = new DataProtectionImpactAssessmentScreening();
		screening.setConclusion(calculateScreeningConclusion(screening.getDpiaScreeningAnswers()));
		dpia.setDpiaScreening(screening);
		screening.setDpia(dpia);

        dpia = save(dpia);

        //find all templated answers
        List<DPIATemplateQuestion> dpiaTemplateQuestions = dpiaTemplateQuestionService.findActiveByAnswerTemplateNotNull();
        List<PlaceholderInfo> placeholderInfo = assets.stream().map(assetService::getDPIAResponsePlaceholderInfo).toList();
        for (DPIATemplateQuestion templateQuestion : dpiaTemplateQuestions) {
            String templateAnswer = templateQuestion.getAnswerTemplate()
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_DATA_WHO.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.map(PlaceholderInfo::getSelectedAccessWhoTitles)
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_DATA_HOW_MANY.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.map(PlaceholderInfo::getSelectedAccessCountTitle)
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_DATA_TYPES.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.flatMap(p -> p.getPersonalDataTypesTitles().stream())
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_DATA_TYPES_FREETEXT.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.map(PlaceholderInfo::getTypesOfPersonalInformationFreetext)
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_CATEGORIES_OF_REGISTERED.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.flatMap(p -> p.getCategoriesOfRegisteredTitles().stream())
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_PERSONAL_HOW_LONG.getPlaceholder(), String.join(", ", placeholderInfo.stream()
						.map(PlaceholderInfo::getHowLongTitle)
						.filter(s->!s.isEmpty())
						.toList()))
                .replace(DPIAAnswerPlaceholder.DATA_PROCESSING_DELETE_LINK.getPlaceholder(), String.join(", ", assets.stream()
						.filter(a-> a.getDataProcessing().getDeletionProcedureLink() != null && !a.getDataProcessing().getDeletionProcedureLink().isBlank())
						.map(a -> "<a href=\"" + a.getDataProcessing().getDeletionProcedureLink() + "\">" + a.getDataProcessing().getDeletionProcedureLink() + "</a>")
						.toList()));


            //create new DPIAResponseSection & DPIAResponseSectionAnswer with the templated answers
            DPIAResponseSection responseSection = new DPIAResponseSection();
            responseSection.setDpia(dpia);
            responseSection.setDpiaTemplateSection(templateQuestion.getDpiaTemplateSection());
            responseSection.setSelected(true);
            responseSection = dpiaResponseSectionService.save(responseSection);
            dpia.getDpiaResponseSections().add(responseSection);

            DPIAResponseSectionAnswer answer = new DPIAResponseSectionAnswer();
            answer.setDpiaResponseSection(responseSection);
            answer.setDpiaTemplateQuestion(templateQuestion);
            String xhtml = toXHTML(templateAnswer);
            answer.setResponse(xhtml);
            answer = dpiaResponseSectionAnswerService.save(answer);
            responseSection.getDpiaResponseSectionAnswers().add(answer);

        }

        return save(dpia);
    }

    /**
     * Creates a default external DPIA, saving it to db and returning the saved entity
     * @param assets
     * @param externalLink
     * @param name Name of the DPIA. If null, set to default (asset.name + " Konsekvensaanalyse")
     * @return
     */
	@Transactional
    public DPIA createExternal(List<Asset> assets, String externalLink, String name, LocalDate userUpdatedDate,String responsibleUserUuid, String responsibleOuUuid) {
        DPIA dpia = new DPIA();
        dpia.setName(name == null || name.isBlank() ? "Konsekvensanalyse" : name);
        dpia.setAssets(assets);
        dpia.setFromExternalSource(true);
        dpia.setUserUpdatedDate(userUpdatedDate);
        dpia.setExternalLink(externalLink);
		if (responsibleUserUuid != null) {
			User user = userService.findByUuid(responsibleUserUuid).orElse(null);
			dpia.setResponsibleUser(user);
		}
		if (responsibleOuUuid != null) {
			OrganisationUnit ou = organisationService.get(responsibleOuUuid).orElse(null);
			dpia.setResponsibleOu(ou);
		}
        return save(dpia);
    }

    /**
     * editor does not generate valid XHTML. At least the <br/> and <img/> tags are not closed,
     * so we need to close them, otherwise our PDF processing will fail.
     */
	public String toXHTML(String html) throws IOException {
        CleanerProperties properties = new CleanerProperties();
        properties.setOmitXmlDeclaration(true);
        TagNode tagNode = new HtmlCleaner(properties).clean(html);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        new BrowserCompactXmlSerializer(properties).writeToStream(tagNode, bos);

        return (bos.toString(StandardCharsets.UTF_8));
    }

	/**
	 * Calculates the danger indicator for a screening by the following rules:
	 * If all answers are blank -> Grey
	 * If one of the "critical" questions have a dangerous answer -> Red
	 * If two or more sections contains dangerous answers -> Red
	 * If exactly one section contains dangerous answers - > Yellow
	 * Otherwise -> Green
	 * @param screeningAnswers
	 * @return
	 */
	public DPIAScreeningConclusion calculateScreeningConclusion( List<DataProtectionImpactScreeningAnswer> screeningAnswers) {
		if(screeningAnswers.stream().allMatch(a -> a.getAnswer().isBlank())) {
			return DPIAScreeningConclusion.GREY;
		}

		List<String> dangerousAnswers = List.of("dpia-yes", "dpia-dont-know", "dpia-partially");
		List<String> criticalQuestionsIdentifiers = List.of("dpia-7");

		boolean containsCritical = screeningAnswers.stream()
				.filter(s -> criticalQuestionsIdentifiers.contains(s.getChoice().getIdentifier()))
				.anyMatch(s -> dangerousAnswers.contains(s.getAnswer()));
		if (containsCritical) {
			return DPIAScreeningConclusion.RED;
		}

		Set<String> dangerousSections = new HashSet<>();

		for (var answer : screeningAnswers) {
			if (dangerousAnswers.contains(answer.getAnswer())){
				dangerousSections.add(answer.getChoice().getCategory());
			}
		}

		int dangerousAnswerCount = dangerousSections.size();

		if(dangerousAnswerCount == 1) {
			return DPIAScreeningConclusion.YELLOW;
		} else if(dangerousAnswerCount > 1) {
			return DPIAScreeningConclusion.RED;
		}
		return DPIAScreeningConclusion.GREEN;
	}

	public Set<DPIA> findByOwnedAsset(String userUuid) {
		return dpiaDao.findByAssets_ResponsibleUsers_UuidContainsOrAssets_Managers_UuidContains(userUuid, userUuid);
	}

	public Page<DPIAGrid> getDPIAs(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		Page<DPIAGrid> dpiaGrids;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			// Logged-in user can see all
			dpiaGrids = dpiaGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, DPIAGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					DPIAGrid.class
			);
		}
		else {
			// Logged-in user can see only own
			dpiaGrids = dpiaGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, DPIAGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					DPIAGrid.class
			);
		}
		return dpiaGrids;
	}

	public List<DPIA> getByIds (List<Long> ids) {
		return dpiaDao.findAllById(ids);
	}

	@Override
	@Transactional
	public Tag addTag(Long entityId, Tag tag) {
		DPIA entity = dpiaDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(DPIA.class.getSimpleName() + " not found with id: " + entityId));

		entity.getTags().add(tag);
		dpiaDao.save(entity);

		return tag;
	}

	@Override
	@Transactional
	public Tag removeTag(Long entityId, Long tagId) {
		DPIA entity = dpiaDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(DPIA.class.getSimpleName() + " not found with id: " + entityId));

		Set<Tag> tags = entity.getTags();
		Tag tag = tags.stream().filter(t -> t.getId() == tagId).findAny().orElse(null);
		if (tag != null) {
			entity.getTags().remove(tag);
			dpiaDao.save(entity);
		}
		return tag;
	}

	@Override
	public Class<DPIA> getEntityType() {
		return DPIA.class;
	}
	@Override
	public Set<Tag> findTagsByEntityId(Long entityId) {
		return dpiaDao.findTagsByEntityId(entityId);
	}

	@Override
	public Set<Tag> findTagsByEntityIds(Collection<Long> entityIds) {
		return dpiaDao.findTagsByEntityIds(entityIds);
	}

	public List<DPIA> findByIds(List<Long> ids, User user) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		// Fetch all DPIAs by IDs
		List<DPIA> dpias = dpiaDao.findAllById(ids);

		// Apply security filtering
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return dpias;
		} else {
			// User can only read DPIAs they are responsible for
			String userUuid = user.getUuid();
			Set<DPIA> ownedAssetDPIAs = findByOwnedAsset(userUuid);
			Set<Long> ownedAssetDPIAIds = ownedAssetDPIAs.stream()
					.map(DPIA::getId)
					.collect(Collectors.toSet());

			return dpias.stream()
					.filter(dpia -> {
						boolean isRiskOwner = dpia.getResponsibleUser() != null &&
								dpia.getResponsibleUser().getUuid().equals(userUuid);
						boolean isAssetOwner = ownedAssetDPIAIds.contains(dpia.getId());
						boolean isApprover = dpia.getDpiaReports().stream()
								.anyMatch(r -> r.getReportApproverUuid().equalsIgnoreCase(userUuid));

						return isRiskOwner || isAssetOwner || isApprover;
					})
					.toList();
		}
	}
}
