package dk.digitalidentity.controller.api;

import dk.digitalidentity.event.ThreatAssessmentUpdatedEvent;
import dk.digitalidentity.mapping.RiskAssessmentApiMapper;
import dk.digitalidentity.model.api.AssetReferenceEO;
import dk.digitalidentity.model.api.EntityReferenceEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.RiskAssessmentCreateEO;
import dk.digitalidentity.model.api.RiskAssessmentEO;
import dk.digitalidentity.model.api.RiskAssessmentUpdateEO;
import dk.digitalidentity.model.api.ThreatCatalogReferenceEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.tag.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/risk-assessments")
@Tag(name = "Risk assessments resource")
@RequiredArgsConstructor
public class RiskAssessmentApiController {
	private final ThreatAssessmentService threatAssessmentService;
	private final RiskAssessmentApiMapper riskAssessmentMapper;
	private final RelationService relationService;
	private final AssetService assetService;
	private final RegisterService registerService;
	private final SupplierService supplierService;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final TagService tagService;
	private final CatalogService catalogService;
	private final TaskService taskService;
	private final ApplicationEventPublisher eventPublisher;
	private final EntityManager entityManager;

	// What a risk assessment is about, resolved from the references sent by the client
	private record Subject(List<Asset> assets, Register register, Supplier supplier) {
	}

	@Operation(summary = "Fetch a risk assessment")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a risk assessment"),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public RiskAssessmentEO read(@PathVariable final Long id) {
		return toEO(findAssessment(id));
	}

	@Operation(summary = "List all risk assessments", description = "The result is ordered by id. Opted out risk assessments are included, see the hidden field. The threats are a separate resource under /risk-assessments/{id}/threats.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All risk assessments"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<RiskAssessmentEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		final var result = threatAssessmentService.getPaged(pageSize, page);
		return PageEO.<RiskAssessmentEO>builder()
				.content(result.getContent().stream().map(this::toEO).toList())
				.count(result.getNumberOfElements())
				.totalCount(result.getTotalElements())
				.totalPages(result.getTotalPages())
				.page(result.getNumber())
				.build();
	}

	@Operation(summary = "Create a risk assessment", description = "Works like creating a risk assessment in the user interface: the type decides what it has to be about, at least one of registered, organisation and society has to be assessed, and the overall assessment is calculated. Sending an externalLink creates an external risk assessment, which only links to an analysis made elsewhere. No task or mail is created.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created risk assessment"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public RiskAssessmentEO create(@Valid @RequestBody final RiskAssessmentCreateEO riskAssessmentCreateEO) {
		final boolean external = StringUtils.hasText(riskAssessmentCreateEO.getExternalLink());
		final ThreatAssessmentType type = ThreatAssessmentType.valueOf(riskAssessmentCreateEO.getType().name());
		if (!external && !riskAssessmentCreateEO.isRegistered() && !riskAssessmentCreateEO.isOrganisation() && !riskAssessmentCreateEO.isSociety()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one of registered, organisation and society has to be assessed");
		}
		final Subject subject = findSubject(riskAssessmentCreateEO, type);

		final ThreatAssessment assessment = new ThreatAssessment();
		assessment.setThreatAssessmentType(type);
		assessment.setFromExternalSource(external);
		if (external) {
			assessment.setExternalLink(riskAssessmentCreateEO.getExternalLink());
			requireNoCatalogs(riskAssessmentCreateEO);
		} else {
			assessment.setRegistered(riskAssessmentCreateEO.isRegistered());
			assessment.setOrganisation(riskAssessmentCreateEO.isOrganisation());
			assessment.setSociety(riskAssessmentCreateEO.isSociety());
			assessment.setAuthenticity(riskAssessmentCreateEO.isAuthenticity());
			assessment.setInherit(riskAssessmentCreateEO.isInherit() && type == ThreatAssessmentType.ASSET);
			assessment.setThreatCatalogs(findCatalogs(riskAssessmentCreateEO.getThreatCatalogs()));
		}
		applyCommonFields(riskAssessmentCreateEO, assessment);

		final ThreatAssessment saved = threatAssessmentService.save(assessment);
		relateNewSubject(saved, subject);
		threatAssessmentService.setThreatAssessmentColor(saved);
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(saved.getId()).build());
		// Calculating the colour saves the assessment again, so its version has to settle before it is returned
		entityManager.flush();
		entityManager.refresh(saved);
		return toEO(saved);
	}

	@Operation(summary = "Update a risk assessment", description = "Updates a risk assessment, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Fields and lists that are left out are cleared. The type, the areas that are assessed (registered, organisation, society, authenticity) and inherit cannot be changed, and the revision and opted out status cannot be set here. <b>Removing a threat catalog deletes the answers to its threats</b>, and that cannot be undone. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final RiskAssessmentUpdateEO riskAssessmentUpdateEO) {
		final ThreatAssessment assessment = findAssessment(id);
		if (assessment.getVersion() != riskAssessmentUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		if (assessment.getThreatAssessmentType() != ThreatAssessmentType.valueOf(riskAssessmentUpdateEO.getType().name())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The type cannot be changed");
		}
		final Subject subject = findSubject(riskAssessmentUpdateEO, assessment.getThreatAssessmentType());

		if (assessment.isFromExternalSource()) {
			assessment.setExternalLink(riskAssessmentUpdateEO.getExternalLink());
			requireNoCatalogs(riskAssessmentUpdateEO);
		} else {
			if (StringUtils.hasText(riskAssessmentUpdateEO.getExternalLink())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only external risk assessments have a link");
			}
			threatAssessmentService.handleThreatCatalogChanges(assessment, findCatalogs(riskAssessmentUpdateEO.getThreatCatalogs()));
			// Removing a catalog deletes its answers with a query, so the assessment is reloaded to calculate the colour without them
			entityManager.flush();
			entityManager.refresh(assessment);
		}
		applyCommonFields(riskAssessmentUpdateEO, assessment);
		replaceSubject(assessment, subject);
		threatAssessmentService.save(assessment);
		threatAssessmentService.setThreatAssessmentColor(assessment);
		eventPublisher.publishEvent(ThreatAssessmentUpdatedEvent.builder().threatAssessmentId(id).build());
	}

	@Operation(summary = "Delete a risk assessment", description = "Deletes the risk assessment, its answers and the controls related to it or to its answers")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Risk assessment not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		final ThreatAssessment assessment = findAssessment(id);
		// The related controls are deleted along with the risk assessment, as in the user interface
		final List<Task> tasks = new ArrayList<>(taskService.findRelatedTasks(assessment, task -> task.getTaskType() == TaskType.CHECK));
		assessment.getThreatAssessmentResponses().forEach(response -> tasks.addAll(taskService.findRelatedTasks(response, task -> true)));
		taskService.deleteAll(tasks);
		threatAssessmentService.deleteById(id);
	}

	private ThreatAssessment findAssessment(final Long id) {
		return threatAssessmentService.findById(id)
				// A deleted risk assessment is only marked as deleted, and loading by id does not filter on that
				.filter(assessment -> !assessment.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Risk assessment not found"));
	}

	private RiskAssessmentEO toEO(final ThreatAssessment assessment) {
		final RiskAssessmentEO eo = riskAssessmentMapper.toEO(assessment);
		if (assessment.getThreatAssessmentType() == null) {
			return eo;
		}
		switch (assessment.getThreatAssessmentType()) {
			case ASSET -> eo.setAssets(relatedIds(assessment, RelationType.ASSET).stream()
					.map(assetService::findById)
					.flatMap(Optional::stream)
					.map(asset -> AssetReferenceEO.builder().id(asset.getId()).name(asset.getName()).build())
					.toList());
			case REGISTER -> relatedIds(assessment, RelationType.REGISTER).stream()
					.map(registerService::findNotDeleted)
					.flatMap(Optional::stream)
					.findFirst()
					.ifPresent(register -> eo.setRegister(EntityReferenceEO.builder().id(register.getId()).name(register.getName()).build()));
			case SUPPLIER -> relatedIds(assessment, RelationType.SUPPLIER).stream()
					.map(supplierService::get)
					.flatMap(Optional::stream)
					.filter(supplier -> !supplier.isDeleted())
					.findFirst()
					.ifPresent(supplier -> eo.setSupplier(EntityReferenceEO.builder().id(supplier.getId()).name(supplier.getName()).build()));
			default -> {
			}
		}
		return eo;
	}

	private void applyCommonFields(final RiskAssessmentCreateEO eo, final ThreatAssessment assessment) {
		assessment.setName(eo.getName());
		assessment.setResponsibleUser(findUser(eo.getResponsibleUser()));
		assessment.setResponsibleOu(findOrganisationUnit(eo.getResponsibleOu()));
		assessment.setPresentAtMeeting(findUsers(eo.getPresentAtMeeting()));
		assessment.setComment(eo.getComment());
		assessment.getTags().clear();
		if (eo.getTags() != null) {
			eo.getTags().forEach(tag -> assessment.getTags().add(tagService.findById(tag.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag not found"))));
		}
		ApiProperties.replace(assessment, eo.getProperties(), Set.of());
	}

	// The same rules as the user interface: the type decides what the assessment has to be about
	private Subject findSubject(final RiskAssessmentCreateEO eo, final ThreatAssessmentType type) {
		final boolean hasAssets = eo.getAssets() != null && !eo.getAssets().isEmpty();
		final boolean hasRegister = eo.getRegister() != null;
		final boolean hasSupplier = eo.getSupplier() != null;
		if (type == ThreatAssessmentType.ASSET && !hasAssets) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A risk assessment of type ASSET needs at least one asset");
		}
		if (type == ThreatAssessmentType.REGISTER && !hasRegister) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A risk assessment of type REGISTER needs a register");
		}
		if (type == ThreatAssessmentType.SUPPLIER && !hasSupplier) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A risk assessment of type SUPPLIER needs a supplier");
		}
		if ((hasAssets && type != ThreatAssessmentType.ASSET)
				|| (hasRegister && type != ThreatAssessmentType.REGISTER)
				|| (hasSupplier && type != ThreatAssessmentType.SUPPLIER)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A risk assessment of type " + type + " cannot be about assets, a register or a supplier that do not fit the type");
		}
		return new Subject(
				hasAssets ? findAssets(eo.getAssets()) : List.of(),
				hasRegister ? findRegister(eo.getRegister()) : null,
				hasSupplier ? findSupplier(eo.getSupplier()) : null);
	}

	private void relateNewSubject(final ThreatAssessment assessment, final Subject subject) {
		subject.assets().forEach(asset -> relationService.addRelation(assessment, asset));
		if (assessment.isInherit() && !subject.assets().isEmpty()) {
			threatAssessmentService.inheritRisk(assessment, subject.assets());
		}
		if (subject.register() != null) {
			relationService.addRelation(assessment, subject.register());
		}
		if (subject.supplier() != null) {
			relationService.addRelation(assessment, subject.supplier());
		}
	}

	// Only the relations to assets, the register and the supplier are replaced, other relations such as controls are left alone
	private void replaceSubject(final ThreatAssessment assessment, final Subject subject) {
		replaceRelations(assessment, RelationType.ASSET, new ArrayList<>(subject.assets()));
		replaceRelations(assessment, RelationType.REGISTER, subject.register() == null ? List.of() : List.of(subject.register()));
		replaceRelations(assessment, RelationType.SUPPLIER, subject.supplier() == null ? List.of() : List.of(subject.supplier()));
	}

	private void replaceRelations(final ThreatAssessment assessment, final RelationType relationType, final List<? extends Relatable> wanted) {
		final Set<Long> wantedIds = wanted.stream().map(Relatable::getId).collect(Collectors.toSet());
		final List<Relation> existing = relationService.findRelatedToWithType(assessment, relationType);
		relationService.deleteAll(existing.stream()
				.filter(relation -> !wantedIds.contains(otherId(relation, relationType)))
				.toList());
		final Set<Long> existingIds = existing.stream().map(relation -> otherId(relation, relationType)).collect(Collectors.toSet());
		wanted.stream()
				.filter(relatable -> !existingIds.contains(relatable.getId()))
				.forEach(relatable -> relationService.addRelation(assessment, relatable));
	}

	private List<Long> relatedIds(final ThreatAssessment assessment, final RelationType relationType) {
		return relationService.findRelatedToWithType(assessment, relationType).stream()
				.map(relation -> otherId(relation, relationType))
				.toList();
	}

	private static Long otherId(final Relation relation, final RelationType relationType) {
		return relation.getRelationAType() == relationType ? relation.getRelationAId() : relation.getRelationBId();
	}

	private static void requireNoCatalogs(final RiskAssessmentCreateEO eo) {
		if (eo.getThreatCatalogs() != null && !eo.getThreatCatalogs().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An external risk assessment has no threat catalogs");
		}
	}

	private List<ThreatCatalog> findCatalogs(final List<ThreatCatalogReferenceEO> references) {
		if (references == null || references.isEmpty()) {
			return new ArrayList<>();
		}
		final Set<String> identifiers = references.stream().map(ThreatCatalogReferenceEO::getIdentifier).collect(Collectors.toCollection(LinkedHashSet::new));
		final List<ThreatCatalog> catalogs = catalogService.findByIdentifierIn(identifiers);
		if (catalogs.size() != identifiers.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Threat catalog not found");
		}
		return new ArrayList<>(catalogs);
	}

	private List<Asset> findAssets(final List<AssetReferenceEO> references) {
		final Set<Long> ids = references.stream().map(AssetReferenceEO::getId).collect(Collectors.toCollection(LinkedHashSet::new));
		final List<Asset> assets = assetService.findAllById(ids);
		if (assets.size() != ids.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Asset not found");
		}
		return new ArrayList<>(assets);
	}

	private Register findRegister(final EntityReferenceEO reference) {
		return registerService.findNotDeleted(reference.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Register not found"));
	}

	private Supplier findSupplier(final EntityReferenceEO reference) {
		return supplierService.get(reference.getId())
				.filter(supplier -> !supplier.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier not found"));
	}

	private User findUser(final UserWriteEO reference) {
		if (reference == null) {
			return null;
		}
		return Optional.ofNullable(reference.getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "User not found"));
	}

	private List<User> findUsers(final List<UserWriteEO> references) {
		if (references == null) {
			return new ArrayList<>();
		}
		return references.stream().map(this::findUser).distinct().collect(Collectors.toCollection(ArrayList::new));
	}

	private OrganisationUnit findOrganisationUnit(final OrganisationUnitEO reference) {
		if (reference == null || !StringUtils.hasText(reference.getUuid())) {
			return null;
		}
		return organisationService.findByUuid(reference.getUuid())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible organisation unit not found"));
	}
}
