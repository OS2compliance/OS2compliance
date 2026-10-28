package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.RelationDao;
import dk.digitalidentity.event.RelationUpdatedEvent;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.RelationCreateEO;
import dk.digitalidentity.model.api.RelationEO;
import dk.digitalidentity.model.api.RelationUpdateEO;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.RelationProperty;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.service.RelatableService;
import dk.digitalidentity.service.RelationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.ASSOCIATED_ASSET_DPIA_PROPERTY;
import static dk.digitalidentity.Constants.ASSOCIATED_DOCUMENT_PROPERTY;
import static dk.digitalidentity.Constants.ASSOCIATED_INSPECTION_PROPERTY;
import static dk.digitalidentity.Constants.ASSOCIATED_THREAT_ASSESSMENT_PROPERTY;

@RestController
@RequestMapping(value = "/api/v1/relations")
@Tag(name = "Relations resource")
@RequiredArgsConstructor
public class RelationApiController {
	// These are kept up by OS2compliance, or by an integration, or have a dedicated endpoint
	private static final Set<RelationType> NOT_MANAGED_BY_CLIENTS = Set.of(
			RelationType.TASK_LOG, RelationType.THREAT_ASSESSMENT_RESPONSE, RelationType.DBSASSET, RelationType.DBSOVERSIGHT);
	private static final Set<RelationType> SUBJECTS_OF_A_RISK_ASSESSMENT = Set.of(
			RelationType.ASSET, RelationType.REGISTER, RelationType.SUPPLIER);
	private static final Set<RelationType> SOURCES_OF_A_GENERATED_TASK = Set.of(
			RelationType.DOCUMENT, RelationType.THREAT_ASSESSMENT, RelationType.DPIA, RelationType.ASSET);
	private static final Set<String> GENERATED_TASK_PROPERTIES = Set.of(
			ASSOCIATED_DOCUMENT_PROPERTY, ASSOCIATED_THREAT_ASSESSMENT_PROPERTY, ASSOCIATED_ASSET_DPIA_PROPERTY, ASSOCIATED_INSPECTION_PROPERTY);

	private final RelationDao relationDao;
	private final RelationService relationService;
	private final RelatableService relatableService;
	private final ApplicationEventPublisher eventPublisher;

	@Operation(summary = "List the relations of a resource", description = "Lists what the resource is related to, whichever side of the relation it is on. Relations to deleted resources are left out. Any kind of resource has an ID that is unique across all kinds, so the ID of a task, an asset or a document can be used directly.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The relations of the resource"),
			@ApiResponse(responseCode = "404", description = "Resource not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<RelationEO> list(@Parameter(description = "ID of the resource") @RequestParam("relatableId") final Long relatableId,
			@Parameter(description = "Only list relations to this kind of resource") @RequestParam(value = "type", required = false) final RelationEO.Type type) {
		final Relatable relatable = findRelatable(relatableId);
		final List<Relation> relations = relationDao.findAllRelatedTo(relatable.getId());
		final Map<Long, Relatable> related = relatableService.findAllById(relations.stream()
						.map(relation -> otherId(relation, relatableId)).distinct().toList()).stream()
				.filter(other -> !other.isDeleted())
				.collect(Collectors.toMap(Relatable::getId, Function.identity()));
		return relations.stream()
				.filter(relation -> related.containsKey(otherId(relation, relatableId)))
				.map(relation -> toEO(relation, related.get(otherId(relation, relatableId))))
				.filter(relationEO -> type == null || relationEO.getRelatedType() == type)
				.toList();
	}

	@Operation(summary = "Relate two resources", description = "Relates the two resources, or does nothing if they are already related, so the same call can be repeated. The existing relation is returned with status 200, and a new one with status 201. Relations that OS2compliance keeps up itself cannot be added: task logs, the threats of a risk assessment (use the precautions of its threats), what a risk assessment is about, and DBS resources.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The relation that was created"),
			@ApiResponse(responseCode = "200", description = "The two were already related"),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the relation cannot be added", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "One of the resources was not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	public ResponseEntity<RelationEO> create(@Valid @RequestBody final RelationCreateEO relationCreateEO) {
		if (Objects.equals(relationCreateEO.getRelatableId(), relationCreateEO.getRelatedId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A resource cannot be related to itself");
		}
		final Relatable relatable = findRelatable(relationCreateEO.getRelatableId());
		final Relatable related = findRelatable(relationCreateEO.getRelatedId());
		requireManualRelation(relatable.getRelationType(), related.getRelationType());

		final boolean existed = relationDao.findAllRelatedTo(relatable.getId()).stream()
				.anyMatch(relation -> Objects.equals(otherId(relation, relatable.getId()), related.getId()));
		final Relation relation = relationService.addRelation(relatable, related);
		if (relationCreateEO.getProperties() != null) {
			setProperties(relation, relationCreateEO.getProperties());
		}
		return ResponseEntity.status(existed ? HttpStatus.OK : HttpStatus.CREATED).body(toEO(relation, related));
	}

	@Operation(summary = "Update the properties of a relation", description = "Replaces the properties of the relation itself, so properties that are left out are removed.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Relation not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{relationId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long relationId, @RequestBody final RelationUpdateEO relationUpdateEO) {
		final Relation relation = findRelation(relationId);
		requireManualRelation(relation.getRelationAType(), relation.getRelationBType());
		setProperties(relation, relationUpdateEO.getProperties() == null ? Map.of() : relationUpdateEO.getProperties());
		eventPublisher.publishEvent(new RelationUpdatedEvent(relation.getId()));
	}

	@Operation(summary = "Delete a relation", description = "Removes the relation between the two resources, and nothing else. Relations that OS2compliance keeps up itself cannot be deleted, and neither can the relation between a generated task and the document, risk assessment, DPIA or asset it was generated for.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The relation cannot be deleted", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Relation not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{relationId}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long relationId) {
		final Relation relation = findRelation(relationId);
		requireManualRelation(relation.getRelationAType(), relation.getRelationBType());
		requireNotGeneratedForTask(relation);
		relationService.delete(relation);
	}

	private Relatable findRelatable(final Long id) {
		return relatableService.findById(id)
				.filter(relatable -> !relatable.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource " + id + " not found"));
	}

	private Relation findRelation(final Long id) {
		return relationService.findRelationById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Relation not found"));
	}

	private static void requireManualRelation(final RelationType first, final RelationType second) {
		if (NOT_MANAGED_BY_CLIENTS.contains(first) || NOT_MANAGED_BY_CLIENTS.contains(second)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Relations of this kind are kept up by OS2compliance and cannot be changed here");
		}
		if ((first == RelationType.THREAT_ASSESSMENT && SUBJECTS_OF_A_RISK_ASSESSMENT.contains(second))
				|| (second == RelationType.THREAT_ASSESSMENT && SUBJECTS_OF_A_RISK_ASSESSMENT.contains(first))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "What a risk assessment is about is changed through the risk assessment");
		}
	}

	// A generated task keeps the revision of what it was generated for up to date, so it has to stay related to it
	private void requireNotGeneratedForTask(final Relation relation) {
		final Relatable first = relatableService.findById(relation.getRelationAId()).orElse(null);
		final Relatable second = relatableService.findById(relation.getRelationBId()).orElse(null);
		if (first == null || second == null) {
			return;
		}
		if (isGeneratedFor(first, second) || isGeneratedFor(second, first)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The task was generated for this resource and has to stay related to it");
		}
	}

	private static boolean isGeneratedFor(final Relatable task, final Relatable source) {
		return task.getRelationType() == RelationType.TASK
				&& SOURCES_OF_A_GENERATED_TASK.contains(source.getRelationType())
				&& task.getProperties().stream().anyMatch(property -> GENERATED_TASK_PROPERTIES.contains(property.getKey()));
	}

	private static void setProperties(final Relation relation, final Map<String, String> properties) {
		relation.getProperties().clear();
		properties.forEach((key, value) -> relation.getProperties().add(RelationProperty.builder()
				.relation(relation)
				.key(key)
				.value(value)
				.build()));
	}

	private static Long otherId(final Relation relation, final Long id) {
		return Objects.equals(relation.getRelationAId(), id) ? relation.getRelationBId() : relation.getRelationAId();
	}

	private static RelationEO toEO(final Relation relation, final Relatable related) {
		final Map<String, String> properties = new HashMap<>();
		relation.getProperties().forEach(property -> properties.put(property.getKey(), property.getValue()));
		return RelationEO.builder()
				.relationId(relation.getId())
				.relatedId(related.getId())
				.relatedType(RelationEO.Type.valueOf(related.getRelationType().name()))
				.relatedName(related.getName())
				.properties(properties)
				.build();
	}
}
