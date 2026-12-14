package dk.digitalidentity.service;

import dk.digitalidentity.dao.ConsequenceAssessmentDao;
import dk.digitalidentity.dao.RegisterDao;
import dk.digitalidentity.dao.grid.RegisterGridDao;
import dk.digitalidentity.model.entity.ConsequenceAssessment;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.DataProcessingCategoriesRegistered;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.RelationProperty;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.data_processing.DataProcessingInfoReceiver;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.grid.RegisterGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.tag.TagableService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;

@Service
@RequiredArgsConstructor
public class RegisterService implements TagableService<Register> {
    private final RegisterDao registerDao;
	private final RegisterGridDao registerGridDao;
    private final ConsequenceAssessmentDao consequenceAssessmentDao;
	private final RelationService relationService;
	private final RelatableService relatableService;

	public static final int NAME_MAX_LENGTH = 768;

	private static final List<RelationType> COPIED_RELATION_TYPES = List.of(RelationType.ASSET, RelationType.SUPPLIER, RelationType.DOCUMENT);

	public boolean isResponsibleFor(Register register) {
		return register.getResponsibleUsers().stream().anyMatch(user -> user.getUuid().equals(SecurityUtil.getPrincipalUuid()))
				|| register.getCustomResponsibleUsers().stream().anyMatch(user -> user.getUuid().equals(SecurityUtil.getPrincipalUuid()));
	}

    public Optional<Register> findById(final Long id) {
        return registerDao.findById(id);
    }

    public List<Register> findAllArticle30() {
        return registerDao.findByPackageName("kl_article30");
    }

    public List<Register> findAllByRelations(final List<Relation> relations) {
        final List<Long> lookupIds = relations.stream()
            .map(r -> r.getRelationAType() == RelationType.REGISTER
                ? r.getRelationAId()
                : r.getRelationBId())
            .toList();
        return registerDao.findAllById(lookupIds);
    }

    public List<Register> findAll() {
        return registerDao.findByDeletedFalse();
    }

    public List<Register> findAllOrdered() {
        return registerDao.findByDeletedFalse()
            .stream()
            .sorted((r1, r2) -> {
                final String[] splits1 = StringUtils.split(r1.getName(), " ");
                final String[] splits2 = StringUtils.split(r2.getName(), " ");
                if (splits1.length > 1 && splits2.length > 1) {
                    final String d1 = StringUtils.getDigits(splits1[0]);
                    final String d2 = StringUtils.getDigits(splits2[0]);
                    if (d1.isEmpty() && d2.isEmpty()) {
                        return splits1[0].compareTo(splits2[0]);
                    } else if (!d1.isEmpty() && !d2.isEmpty()) {
                        return (Long.parseLong(d1) > Long.parseLong(d2)) ? 1 : -1;
                    } else if (d1.isEmpty()) {
                        return 1;
                    } else {
                        return -1;
                    }
                } else if (splits1.length > 1) {
                    return -1;
                } else if (splits2.length > 1) {
                    return 1;
                }
                return 0;
            })
            .collect(Collectors.toList());
    }

    public boolean existByName(final String title) {
        return registerDao.existsByName(title);
    }

	public Optional<Register> findByNamePrefix(final String prefix) {
		return registerDao.findFirstByNameStartingWithIgnoreCase(prefix);
	}

    public Optional<Register> findByName(final String name) {
        return registerDao.findByNameAndDeletedFalse(name);
    }

	public Page<Register> getPaged(final int pageSize, final int page) {
		return registerDao.findAll(PageRequest.of(page, pageSize, Sort.by("id")));
	}

    @Transactional
    public Register save(final Register register) {
        if (register.getDataProcessing() == null) {
            register.setDataProcessing(new DataProcessing());
        }
        final Register savedRegister = registerDao.save(register);
        if (savedRegister.getConsequenceAssessment() == null) {
            ConsequenceAssessment consequenceAssessment = new ConsequenceAssessment();
            consequenceAssessment.setRegister(savedRegister);
            consequenceAssessment = consequenceAssessmentDao.save(consequenceAssessment);
            savedRegister.setConsequenceAssessment(consequenceAssessment);
        }
        return registerDao.saveAndFlush(savedRegister);
    }

	/**
	 * Creates a new register from the source. Assets, suppliers and documents are related to the copy as well, while
	 * tasks, risk assessments and DPIAs stay with the source. The consequence assessment starts out empty.
	 */
	@Transactional
	public Register copy(final Register source, final String name) {
		final Register copy = new Register();
		copy.setName(name);
		// Without this Relatable falls back to "system"
		copy.setCreatedBy(SecurityUtil.getLoggedInUserUuid());

		copy.setDescription(source.getDescription());
		copy.setPurpose(source.getPurpose());
		copy.setPurposeNotes(source.getPurposeNotes());
		copy.setCriticality(source.getCriticality());
		copy.setSecurityPrecautions(source.getSecurityPrecautions());
		copy.setInformationResponsible(source.getInformationResponsible());
		copy.setEmergencyPlanLink(source.getEmergencyPlanLink());
		copy.setInformationObligation(source.getInformationObligation());
		copy.setInformationObligationDesc(source.getInformationObligationDesc());
		copy.setConsent(source.getConsent());
		copy.setStatus(source.getStatus());
		copy.setGdprChoices(mutableCopy(source.getGdprChoices()));
		copy.setSupplementalLegalBasis(source.getSupplementalLegalBasis());
		copy.setOtherLegalReferences(source.getOtherLegalReferences());
		copy.setOldRegisterRegarding(source.getOldRegisterRegarding());
		copy.setRegisterRegarding(new LinkedHashSet<>(source.getRegisterRegarding()));

		copy.setResponsibleUsers(mutableCopy(source.getResponsibleUsers()));
		copy.setCustomResponsibleUsers(mutableCopy(source.getCustomResponsibleUsers()));
		copy.setResponsibleOus(mutableCopy(source.getResponsibleOus()));
		copy.setDepartments(mutableCopy(source.getDepartments()));

		copy.setKleMainGroups(mutableCopy(source.getKleMainGroups()));
		copy.setKleGroups(mutableCopy(source.getKleGroups()));
		copy.setKleSubjects(mutableCopy(source.getKleSubjects()));
		copy.setRelevantKLELegalReferences(mutableCopy(source.getRelevantKLELegalReferences()));
		copy.setTags(mutableCopy(source.getTags()));

		copy.setDataProcessing(copyDataProcessing(source.getDataProcessing()));

		final Register saved = save(copy);
		copyRelations(source, saved);
		return saved;
	}

	private static DataProcessing copyDataProcessing(final DataProcessing source) {
		if (source == null) {
			return null;
		}

		final DataProcessing copy = new DataProcessing();
		copy.setAccessWhoIdentifiers(mutableCopy(source.getAccessWhoIdentifiers()));
		copy.setAccessCountIdentifier(source.getAccessCountIdentifier());
		copy.setPersonCountIdentifier(source.getPersonCountIdentifier());
		copy.setTypesOfPersonalInformationFreetext(source.getTypesOfPersonalInformationFreetext());
		copy.setStorageTimeIdentifiers(mutableCopy(source.getStorageTimeIdentifiers()));
		copy.setDeletionProcedure(source.getDeletionProcedure());
		copy.setDeletionProcedureLink(source.getDeletionProcedureLink());
		copy.setElaboration(source.getElaboration());
		copy.setDeletionAppliesToAll(source.isDeletionAppliesToAll());
		copy.setManagementProcedure(source.getManagementProcedure());
		copy.setUserManagementProcedureLink(source.getUserManagementProcedureLink());
		copy.setLoggingProcedure(source.getLoggingProcedure());
		copy.setLoggingProcedureLink(source.getLoggingProcedureLink());
		copy.setRemarks(source.getRemarks());
		source.getRegisteredCategories().forEach(category -> copy.getRegisteredCategories().add(copyCategory(category, copy)));
		return copy;
	}

	private static DataProcessingCategoriesRegistered copyCategory(final DataProcessingCategoriesRegistered source, final DataProcessing target) {
		final DataProcessingCategoriesRegistered copy = DataProcessingCategoriesRegistered.builder()
				.dataProcessing(target)
				.personCategoriesRegisteredIdentifier(source.getPersonCategoriesRegisteredIdentifier())
				.personCategoriesInformationIdentifiers(mutableCopy(source.getPersonCategoriesInformationIdentifiers()))
				.informationPassedOn(source.getInformationPassedOn())
				.informationReceiversOld(mutableCopy(source.getInformationReceiversOld()))
				.receiverComment(source.getReceiverComment())
				.note(source.getNote())
				.build();
		copy.setInformationReceivers(source.getInformationReceivers().stream()
				.map(receiver -> DataProcessingInfoReceiver.builder()
						.receiverLocation(receiver.getReceiverLocation())
						.choiceValue(receiver.getChoiceValue())
						.dataProcessingCategoriesRegistered(copy)
						.build())
				.collect(Collectors.toCollection(HashSet::new)));
		return copy;
	}

	private void copyRelations(final Register source, final Register copy) {
		final Map<Long, Map<String, String>> propertiesByRelatedId = new LinkedHashMap<>();
		for (final RelationType type : COPIED_RELATION_TYPES) {
			for (final Relation relation : relationService.findRelatedToWithType(source, type)) {
				propertiesByRelatedId.putIfAbsent(relatedId(relation, source), propertiesOf(relation));
			}
		}

		// relate() copies the properties and lets the asset assessment of the copy be calculated
		propertiesByRelatedId.forEach((relatedId, properties) -> relatableService.findById(relatedId)
				.filter(related -> !related.isDeleted())
				.ifPresent(related -> relationService.relate(copy, related, properties)));
	}

	private static Long relatedId(final Relation relation, final Register source) {
		return Objects.equals(relation.getRelationAId(), source.getId()) ? relation.getRelationBId() : relation.getRelationAId();
	}

	private static Map<String, String> propertiesOf(final Relation relation) {
		return relation.getProperties().stream()
				.collect(Collectors.toMap(RelationProperty::getKey, RelationProperty::getValue, (first, second) -> second));
	}

	private static <T> List<T> mutableCopy(final List<T> source) {
		return source == null ? new ArrayList<>() : new ArrayList<>(source);
	}

	private static <T> Set<T> mutableCopy(final Set<T> source) {
		return source == null ? new HashSet<>() : new HashSet<>(source);
	}

    @Transactional
    public void delete(final Register register) {
		relationService.deleteRelatedTo(register.getId());
		register.setDataProcessing(null);
		if (register.getConsequenceAssessment() != null) {
			register.getConsequenceAssessment().setRegister(null);
			register.setConsequenceAssessment(null);
		}
        registerDao.delete(register);
    }

	public Set<Register> findAllUnrelatedRegistersForResponsibleUser(User user) {
		return registerDao.findAllByResponsibleUserAndNotRelatedToAnyAsset(user);
	}

	public boolean isInUseOnConsequenceAssessment(Long existingId) {
		return consequenceAssessmentDao.existsByOrganisationAssessmentColumnsChoiceValueId(existingId);
	}

	public boolean isInUseByChoiceValue(long id) {
		return registerDao.existsByStatusId(id);
	}

	public Page<RegisterGrid> getRegisters(String sortColumn, String sortDirection, Map<String, String> filters, int page, int pageLimit, User user) {
		Page<RegisterGrid> registers;
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			// Logged-in user can see all
			registers = registerGridDao.findAllWithColumnSearch(
					validateSearchFilters(filters, RegisterGrid.class),
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					RegisterGrid.class
			);
		}
		else {
			// Logged-in user can see only own
			registers = registerGridDao.findAllWithAssignedUser(
					validateSearchFilters(filters, RegisterGrid.class),
					user,
					buildPageable(page, pageLimit, sortColumn, sortDirection),
					RegisterGrid.class
			);
		}
		return registers;
	}

	@Override
	@Transactional
	public Tag addTag(Long entityId, Tag tag) {
		Register entity = registerDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Register.class.getSimpleName() + " not found with id: " + entityId));

		entity.getTags().add(tag);
		registerDao.save(entity);

		return tag;
	}

	@Override
	@Transactional
	public Tag removeTag(Long entityId, Long tagId) {
		Register entity = registerDao.findById(entityId)
				.orElseThrow(() -> new EntityNotFoundException(Register.class.getSimpleName() + " not found with id: " + entityId));

		Set<Tag> tags = entity.getTags();
		Tag tag = tags.stream().filter(t -> t.getId() == tagId).findAny().orElse(null);
		if (tag != null) {
			entity.getTags().remove(tag);
			registerDao.save(entity);
		}
		return tag;
	}

	@Override
	public Class<Register> getEntityType() {
		return Register.class;
	}

	@Override
	public Set<Tag> findTagsByEntityId(Long entityId) {
		return registerDao.findTagsByEntityId(entityId);
	}

	@Override
	public Set<Tag> findTagsByEntityIds(Collection<Long> entityIds) {
		return registerDao.findTagsByEntityIds(entityIds);
	}

	public List<RegisterGrid> findByIds(List<Long> ids, User user) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		// Fetch all register grids by IDs
		List<RegisterGrid> registerGrids = registerGridDao.findAllById(ids);

		// Apply security filtering
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return registerGrids;
		} else {
			// User can only read registers they are responsible for
			return registerGrids.stream()
					.filter(rg ->
								rg.getResponsibleUserUuids().contains(user.getUuid()) ||
								rg.getCustomResponsibleUserUuids().contains(user.getUuid())
						   )
					.toList();
		}
	}

	// A deleted register is only marked as deleted, and loading by id does not filter on that
	public Optional<Register> findNotDeleted(final Long id) {
		return registerDao.findById(id).filter(register -> !register.isDeleted());
	}
}
