package dk.digitalidentity.service;

import dk.digitalidentity.dao.RelatableDao;
import dk.digitalidentity.dao.RelationDao;
import dk.digitalidentity.event.RelationAddedEvent;
import dk.digitalidentity.event.RelationUpdatedEvent;
import dk.digitalidentity.model.dto.RelatedDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.dto.RelationDTO;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.RelationProperty;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.enums.RelationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.util.NullSafe.nullSafe;

@Slf4j
@Component
@RequiredArgsConstructor
public class RelationService {
	private final RelationDao relationDao;
	private final RelatableDao relatableDao;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional
	public Relation save(final Relation relation) {
		return relationDao.save(relation);
	}

	@Transactional
	public void delete(final Relation relation) {
		relationDao.delete(relation);
	}

	public Optional<Relation> findRelationById(final Long id) {
		return relationDao.findById(id);
	}

	public List<Relation> findRelatedToWithType(final Relatable relatable, final RelationType relatedType) {
		return relationDao.findRelatedToWithType(relatable.getId(), relatedType);
	}

	public List<Long> findAllIdsRelatedToWithType(final Collection<Long> relatedToIds, final RelationType relatedType) {
		return relationDao.findAllIdsRelatedToWithType(relatedToIds, relatedType);
	}

	public List<Relation> findRelatedToWithType(final Collection<Long> relatedToId, final RelationType relatedType) {
		return relationDao.findRelatedToWithType(relatedToId, relatedType);
	}

	public Relation findRelationEntity(final Relatable relatedTo, final long relatedId, final RelationType relatedType) {
		final List<Relation> related = relationDao.findAllRelatedTo(relatedTo.getId());
		return related.stream()
				.filter(r -> (r.getRelationAId() == relatedId && r.getRelationAType().equals(relatedType)) || (r.getRelationBId() == relatedId && r.getRelationBType().equals(relatedType)))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Relateret entitet ikke fundet"));
	}

	public List<Relatable> findAllRelatedTo(final Relatable relatable) {
		final List<Relation> related = relationDao.findAllRelatedTo(relatable.getId());
		return related.stream()
				.map(r -> Objects.equals(r.getRelationAId(), relatable.getId()) ? r.getRelationBId() : r.getRelationAId())
				// The same pair can be stored more than once — relations carry no unique constraint, and
				// addRelation used to save blindly. Without this, the related entity is listed once per
				// row, so users see the same task or asset several times in the relation lists.
				.distinct()
				.map(rid -> relatableDao.findById(rid).orElseGet(() -> {
					log.warn("Could not look up related entity {}, source relation type {}, id {}", rid, relatable.getRelationType(), relatable.getId());
					return null;
				}))
				.filter(Objects::nonNull)
				.collect(Collectors.toList());
	}

	public <A extends Relatable> List<RelationDTO<A, Relatable>> findRelations(final A relatedTo, final RelationType relatedType) {
		final List<Relation> related = relationDao.findAllRelatedTo(relatedTo.getId());
		return related.stream()
				.filter(r -> r.getRelationAType().equals(relatedType) || r.getRelationBType().equals(relatedType))
				.map(r -> RelationDTO.from(relatedTo, relatableDao.findById(r.getRelationAType() == relatedType
								? r.getRelationAId()
								: r.getRelationBId())
						.orElseThrow(), r))
				.collect(Collectors.toList());
	}

	public List<RelatedDTO> findRelationsAsListDTO(final Relatable relatedTo, final boolean includeTaskLogs) {
		final List<RelatedDTO> relationDTOS = new ArrayList<>();
		for (final Relatable relatable : findAllRelatedTo(relatedTo)) {
			if (!includeTaskLogs && relatable.getRelationType().equals(RelationType.TASK_LOG)) {
				continue;
			}

			if (relatable.getRelationType().equals(RelationType.STANDARD_SECTION)) {
				final StandardSection asStandardSection = (StandardSection) relatable;
				relationDTOS.add(new RelatedDTO(relatable.getId(), relatable.getName(), relatable.getRelationType(),
						extractStandardIdentifier(asStandardSection), false));
			}
			else {
				final boolean inactive = relatable instanceof Asset asset && !asset.isActive();
				relationDTOS.add(new RelatedDTO(relatable.getId(), relatable.getName(), relatable.getRelationType(), null, inactive));
			}
		}
		return relationDTOS;
	}

	public static String extractStandardIdentifier(final StandardSection asStandardSection) {
		final String identifier = nullSafe(() -> asStandardSection.getTemplateSection().getStandardTemplate().getIdentifier());
		if (identifier != null) {
			return identifier;
		}
		return nullSafe(() -> asStandardSection.getTemplateSection().getParent().getStandardTemplate().getIdentifier());
	}

	/**
	 * Set all relations for a given {@link Relatable}
	 * Existing relations not in relatedIds will be deleted
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void setRelationsAbsolute(final Relatable relatable, final Set<Long> relatedIds) {
		final Set<Long> absoteRelationIds = relatedIds == null ? new HashSet<>() : relatedIds;
		final List<Relation> allRelated = relationDao.findAllRelatedTo(relatable.getId());
		// Delete relations that are no longer related to the relatable
		allRelated.stream()
				.filter(r -> !absoteRelationIds.contains(r.getRelationAId()) && !absoteRelationIds.contains(r.getRelationBId()))
				.forEach(relationDao::delete);
		// Create new relations
		absoteRelationIds.stream()
				.filter(rid -> allRelated.stream()
						.noneMatch(r -> Objects.equals(rid, r.getRelationAId()) || Objects.equals(rid, r.getRelationBId()))
				)
				.map(rid -> relatableDao.findById(rid).orElseThrow())
				.forEach(r -> relationDao.save(Relation.builder()
						.relationAId(relatable.getId())
						.relationAType(relatable.getRelationType())
						.relationAName(relatable.getName())
						.relationBId(r.getId())
						.relationBType(r.getRelationType())
						.relationBName(r.getName())
						.build()));
	}

	/**
	 * Relates a and b, or returns the existing relation if they are already related. Idempotent
	 * because several call sites re-add relations they cannot know are already there, and a duplicate
	 * row has no meaning of its own — it only makes the entity show up twice in the relation lists.
	 */
	@Transactional
	public Relation addRelation(final Relatable a, final Relatable b) {
		return findExistingRelation(a.getId(), b.getId())
				.orElseGet(() -> relationDao.save(newRelation(a, b)));
	}

	@Transactional
	public void addRelations(final Relatable a, final List<Relatable> bs) {
		// Seeded with what a is already related to, so add() both skips existing relations and
		// collapses duplicates within bs itself.
		final Set<Long> alreadyRelated = relatedIds(a.getId());
		final List<Relation> relations = bs.stream()
				.filter(b -> alreadyRelated.add(b.getId()))
				.map(b -> newRelation(a, b))
				.toList();
		relationDao.saveAll(relations);
	}

	private Relation newRelation(final Relatable a, final Relatable b) {
		final Relation relation = new Relation();
		relation.setRelationAId(a.getId());
		relation.setRelationAType(a.getRelationType());
		relation.setRelationAName(a.getName());
		relation.setRelationBId(b.getId());
		relation.setRelationBType(b.getRelationType());
		relation.setRelationBName(b.getName());
		return relation;
	}

	/** Looks for an existing relation between the two ids, in either direction. */
	private Optional<Relation> findExistingRelation(final Long aId, final Long bId) {
		return relationDao.findAllRelatedTo(aId).stream()
				.filter(r -> (Objects.equals(r.getRelationAId(), aId) && Objects.equals(r.getRelationBId(), bId))
						|| (Objects.equals(r.getRelationAId(), bId) && Objects.equals(r.getRelationBId(), aId)))
				.findFirst();
	}

	private Set<Long> relatedIds(final Long id) {
		return relationDao.findAllRelatedTo(id).stream()
				.map(r -> Objects.equals(r.getRelationAId(), id) ? r.getRelationBId() : r.getRelationAId())
				.collect(Collectors.toCollection(HashSet::new));
	}

	public void deleteRelatedTo(final Long lid) {
		relationDao.deleteRelatedTo(lid);
	}

	public void deleteAll(final List<Relation> toDelete) {
		relationDao.deleteAll(toDelete);
	}

	@Transactional
	public void deleteAllByIds(final Collection<Long> ids) {
		relationDao.deleteAllById(ids);
	}

	/**
	 * Relates two resources, sets the properties of the relation if there are any, and tells the rest of the application, which
	 * keeps the asset assessment of a register up to date. A null map leaves the properties as they are.
	 */
	@Transactional
	public Relation relate(final Relatable relatable, final Relatable related, final Map<String, String> properties) {
		final Relation relation = addRelation(relatable, related);
		if (properties != null) {
			replaceProperties(relation, properties);
		}
		save(relation);
		eventPublisher.publishEvent(new RelationAddedEvent(relation.getId()));
		return relation;
	}

	@Transactional
	public void updateRelationProperties(final Relation relation, final Map<String, String> properties) {
		replaceProperties(relation, properties);
		eventPublisher.publishEvent(new RelationUpdatedEvent(relation.getId()));
	}

	private static void replaceProperties(final Relation relation, final Map<String, String> properties) {
		relation.getProperties().clear();
		properties.forEach((key, value) -> relation.getProperties().add(RelationProperty.builder()
				.relation(relation)
				.key(key)
				.value(value)
				.build()));
	}
}
