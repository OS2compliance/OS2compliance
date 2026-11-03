package dk.digitalidentity.controller.rest;

import dk.digitalidentity.security.annotations.sections.RequireDPIA;
import dk.digitalidentity.security.annotations.sections.RequireConfiguration;
import dk.digitalidentity.dao.grid.AssetGridDao;
import dk.digitalidentity.event.AssetDPIAKitosEvent;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.mapping.AssetMapper;
import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.dto.PageDTO;
import dk.digitalidentity.model.dto.excel.EntityListItemDTO;
import dk.digitalidentity.model.dto.excel.EntityListRequest;
import dk.digitalidentity.model.dto.excel.ExcelExportRequest;
import dk.digitalidentity.model.dto.excel.ExportMetadataDTO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.model.entity.DataProtectionImpactAssessmentScreening;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.grid.AssetGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireDeleteAll;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.crud.RequireUpdateOwnerOnly;
import dk.digitalidentity.security.annotations.sections.RequireAsset;
import dk.digitalidentity.service.AssetOversightService;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.DPIATemplateQuestionService;
import dk.digitalidentity.service.DPIATemplateSectionService;
import dk.digitalidentity.service.ExcelExportHelperService;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.SecurityUserService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.simple_queue.QueueMessage;
import dk.digitalidentity.simple_queue.json.JsonSimpleMessage;
import dk.digitalidentity.util.ReflectionHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.integration.kitos.KitosConstants.KITOS_ASSET_DPIA_CHANGED_QUEUE;
import static dk.digitalidentity.integration.kitos.KitosConstants.KITOS_DPIA_LAST_SYNC_PROPERTY_KEY;
import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;

@Slf4j
@RestController
@RequestMapping("rest/assets")
@RequireAsset
@RequiredArgsConstructor
public class AssetsRestController {
    private final AssetService assetService;
    private final AssetGridDao assetGridDao;
    private final AssetMapper mapper;
    private final UserService userService;
    private final DPIATemplateQuestionService dpiaTemplateQuestionService;
    private final DPIATemplateSectionService dpiaTemplateSectionService;
    private final AssetOversightService assetOversightService;
	private final DPIAService dPIAService;
	private final ApplicationEventPublisher eventPublisher;
	private final RelationService relationService;
	private final SecurityUserService securityUserService;
	private final ExcelExportHelperService excelExportHelperService;

	@RequireReadOwnerOnly
	@PostMapping("list")
    public PageDTO<AssetDTO> list(
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "limit", defaultValue = "50") int limit,
        @RequestParam(value = "order", required = false) String sortColumn,
        @RequestParam(value = "dir", defaultValue = "ASC") String sortDirection,
        @RequestParam Map<String, String> filters // Dynamic filters for search fields
    ) {
		User user = securityUserService.getCurrentUserOrThrow();

		Page<AssetGrid> assets = assetService.getAssets(sortColumn, sortDirection, filters, page, limit, user);

		Set<Long> entityIds = assets.getContent().stream().map(AssetGrid::getId).collect(Collectors.toSet());
		Map<Long, Tag> tagsById = assetService.findTagsByEntityIds(entityIds).stream()
				.collect(Collectors.toMap(Tag::getId, t -> t, (a, b) -> b));


		return new PageDTO<>(assets.getTotalElements(), mapper.toDTO(assets.getContent(), tagsById));
    }

	@RequireReadOwnerOnly
    @PostMapping("list/{id}")
    public PageDTO<AssetDTO> list(
        @PathVariable(name = "id") final String uuid,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "limit", defaultValue = "50") int limit,
        @RequestParam(value = "order", required = false) String sortColumn,
        @RequestParam(value = "dir", defaultValue = "ASC") String sortDirection,
        @RequestParam Map<String, String> filters // Dynamic filters for search fields
    ) {
        final User user = userService.findByUuid(uuid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		log.info("Listing assets for user {} with principal id {}", user.getUuid(), SecurityUtil.getPrincipalUuid());
        if ( !uuid.equals(SecurityUtil.getPrincipalUuid())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

		Page<AssetGrid> assets = assetGridDao.findAllWithAssignedUser(
				validateSearchFilters(filters, AssetGrid.class),
				user,
				buildPageable(page, limit, sortColumn, sortDirection),
				AssetGrid.class
		);

		Set<Long> entityIds = assets.getContent().stream().map(AssetGrid::getId).collect(Collectors.toSet());
		Map<Long, Tag> tagsById = assetService.findTagsByEntityIds(entityIds).stream()
				.collect(Collectors.toMap(Tag::getId, t -> t, (a, b) -> b));

        return new PageDTO<>(assets.getTotalElements(), mapper.toDTO(assets.getContent(), tagsById));
    }

	@RequireUpdateOwnerOnly
    @PutMapping("{id}/setfield")
    public void setAssetField(@PathVariable("id") final Long id, @RequestParam("name") final String fieldName,
                              @RequestParam(value = "value", required = false) final String value) {
        canSetFieldGuard(fieldName);
        final Asset asset = assetService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!assetService.isEditable(asset)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (fieldName.equals("tiaLink")) {
            asset.getTia().setLink(value);
        } else {
            ReflectionHelper.callSetterWithParam(Asset.class, asset, fieldName, value);
        }
        assetService.save(asset);
    }

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("tia/accept")
	public ResponseEntity<Void> acceptTia(@RequestParam("assetId") final Long assetId,
										  @RequestParam(value = "comment", required = false) final String comment) {
		assetService.acceptTia(assetService.getEditableTia(assetId), comment);
		return ResponseEntity.ok().build();
	}

	@RequireUpdateOwnerOnly
	@Transactional
	@PostMapping("tia/unaccept")
	public ResponseEntity<Void> unacceptTia(@RequestParam("assetId") final Long assetId) {
		assetService.removeTiaAcceptance(assetService.getEditableTia(assetId));
		return ResponseEntity.ok().build();
	}

	@RequireUpdateOwnerOnly
    @RequireAsset
    @RequireDPIA
    @PutMapping("{id}/dpiascreening/setfield")
    public void setDpiaScreeningField(@PathVariable("id") final Long id, @RequestParam("name") final String fieldName,
                                      @RequestParam(value = "value", required = false) final String value) {
        canSetFieldDPIAScreeningGuard(fieldName);
		DPIA dpia = dPIAService.find(id);

        // samme tjek som resten af konsekvensanalysen, så en risikoejer uden aktiver også kan gemme
        if (!dPIAService.isEditable(dpia)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        ReflectionHelper.callSetterWithParam(DataProtectionImpactAssessmentScreening.class, dpia.getDpiaScreening(), fieldName, value);
    }

	@RequireUpdateOwnerOnly
    @Transactional
    @PutMapping("{id}/oversightresponsible")
    public void setOversightResponsible(@PathVariable("id") final Long id, @RequestParam("userUuid") final String userUuid) {
        final Asset asset = assetService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final User user = userService.findByUuid(userUuid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL) && !assetService.isResponsibleFor(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        asset.setOversightResponsibleUser(user);
        if (asset.getSupervisoryModel() == null || !asset.getSupervisoryModel().getIdentifier().startsWith("supervision-model-dbs-123456")) {
            assetOversightService.setAssetsToDbsOversight(Collections.singletonList(asset));
        } else {
            assetOversightService.createOrUpdateAssociatedOversightCheck(asset);
        }
    }

    @Transactional
   	@RequireDeleteOwnerOnly
    @DeleteMapping("{id}/oversightresponsible")
    public void removeOversightResponsibl(@PathVariable("id") final Long id) {
        final Asset asset = assetService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		if (!SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) && !assetService.isResponsibleFor(asset)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

        asset.setOversightResponsibleUser(null);
    }

    public record DPIASetFieldDTO(long id, String fieldName, String value) {}
    @RequireUpdateAll
    @RequireConfiguration
    @PutMapping("dpia/schema/section/setfield")
    public void setDPIASectionField(@RequestBody final DPIASetFieldDTO dto) {
        canSetDPIASectionFieldGuard(dto.fieldName);
        final DPIATemplateSection dpiaTemplateSection = dpiaTemplateSectionService.findById(dto.id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ReflectionHelper.callSetterWithParam(DPIATemplateSection.class, dpiaTemplateSection, dto.fieldName, dto.value);
        dpiaTemplateSectionService.save(dpiaTemplateSection);
    }

    @RequireUpdateAll
    @RequireConfiguration
    @PostMapping("dpia/schema/section/{id}/up")
    public ResponseEntity<HttpStatus> reorderUp(@PathVariable("id") final long id) {
        reorderSections(id, false);
        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireUpdateAll
    @RequireConfiguration
    @PostMapping("dpia/schema/section/{id}/down")
    public ResponseEntity<HttpStatus> reorderDown(@PathVariable("id") final long id) {
        reorderSections(id, true);
        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireUpdateAll
    @RequireConfiguration
    @PostMapping("dpia/schema/question/{id}/up")
    public ResponseEntity<HttpStatus> reorderQuestionUp(@PathVariable("id") final long id) {
        reorderQuestions(id, false);
        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireUpdateAll
    @RequireConfiguration
    @PostMapping("dpia/schema/question/{id}/down")
    public ResponseEntity<HttpStatus> reorderQuestionDown(@PathVariable("id") final long id) {
        reorderQuestions(id, true);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @RequireDeleteAll
    @RequireConfiguration
    @DeleteMapping("dpia/schema/question/{id}/delete")
    public ResponseEntity<HttpStatus> deleteQuestion(@PathVariable("id") final long id) {
        final DPIATemplateQuestion question = dpiaTemplateQuestionService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        question.setDeleted(true);
        dpiaTemplateQuestionService.save(question);
        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireDeleteOwnerOnly
    @Transactional
    @DeleteMapping("oversight/{oversightId}")
    public ResponseEntity<HttpStatus> deleteOversight(@PathVariable("oversightId") Long oversightId) {
        final AssetOversight assetOversight = assetService.getOversight(oversightId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if ( !SecurityUtil.isOperationAllowed(Roles.DELETE_ALL) && assetOversight.getResponsibleUser().getUuid().equals(SecurityUtil.getPrincipalUuid())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        assetOversightService.delete(assetOversight);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @RequireDeleteAll
    @Transactional
    @DeleteMapping("{assetId}/subsupplier/{subSupplierId}")
    public ResponseEntity<HttpStatus> subSupplierDelete(@PathVariable("subSupplierId") final Long subSupplierId,
                                               @PathVariable("assetId") final Long assetId) {
        final Asset asset = assetService.get(assetId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final AssetSupplierMapping subSupplier = asset.getSuppliers().stream().filter(s -> Objects.equals(s.getId(), subSupplierId)).findAny()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        asset.getSuppliers().remove(subSupplier);
        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireCreateAll
	@RequireAsset
	@RequireDPIA
	@PostMapping("{assetId}/dpia/kitos")
	public ResponseEntity<HttpStatus> syncDPIAToKitos(@PathVariable("assetId") final long assetId, HttpServletRequest request) {
		final Asset asset = assetService.get(assetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		List<DPIA> dpiaList = asset.getDpias();
		if (dpiaList.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}

		DPIA latestDPIA = dpiaList.stream()
				.max(Comparator.comparing(DPIA::getCreatedAt))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

		// update last kitos dpia sync property
		asset.getProperties().stream()
				.filter(p -> p.getKey().equals(KITOS_DPIA_LAST_SYNC_PROPERTY_KEY))
				.findFirst()
				.ifPresentOrElse(
						p -> p.setValue(LocalDateTime.now().toString()),
						() -> asset.getProperties().add(Property.builder()
								.key(KITOS_DPIA_LAST_SYNC_PROPERTY_KEY)
								.value(LocalDateTime.now().toString())
								.entity(asset)
								.build())
				);

		// create event
		String kitosUsageId = asset.getProperties().stream().filter(p -> p.getKey().equals(KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY)).map(Property::getValue).findFirst().orElse(null);
		LocalDateTime createdAt = latestDPIA.getCreatedAt();
		ZoneId zoneId = ZoneId.systemDefault(); // eller en specifik zone fx ZoneId.of("Europe/Copenhagen")
		Date createdAtDate = Date.from(createdAt.atZone(zoneId).toInstant());
		AssetDPIAKitosEvent assetDpiaKitosEvent = AssetDPIAKitosEvent.builder()
				.assetId(assetId)
				.assetKitosItSystemUsageId(kitosUsageId)
				.dpiaDate(createdAtDate)
				.dpiaUrl(request.getScheme() + "://" + request.getServerName() + "/dpia/" + latestDPIA.getId())
				.dpiaName(latestDPIA.getName())
				.build();

		eventPublisher.publishEvent(QueueMessage.builder()
				.queue(KITOS_ASSET_DPIA_CHANGED_QUEUE)
				.priority(1L)
				.body(JsonSimpleMessage.toJson(assetDpiaKitosEvent))
				.build());
		return new ResponseEntity<>(HttpStatus.OK);
	}

	public record HierarchyNode(String id, String name, String parentId, String assetId) {}

	@Transactional
	@GetMapping("{assetId}/hierarchy")
	public ResponseEntity<List<HierarchyNode>> getAssetHierarchy(@PathVariable Long assetId) {
		final Asset asset = assetService.findById(assetId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		List<HierarchyNode> response = buildCompleteHierarchy(asset);
		return ResponseEntity.ok(response);
	}

	private List<HierarchyNode> buildCompleteHierarchy(Asset rootAsset) {
		List<HierarchyNode> allNodes = new ArrayList<>();
		Set<String> visitedPaths = new HashSet<>();

		// Start recursive building from root
		addAssetAndChildren(rootAsset, null, allNodes, visitedPaths, 0, "");

		return allNodes;
	}

	private void addAssetAndChildren(Asset asset, String parentId, List<HierarchyNode> allNodes, Set<String> visitedPaths, int depth, String currentPath) {
		// Prevent infinite depth - show max 10 levels
		if (depth > 9) {
			return;
		}

		// Create unique path to track this specific branch
		String newPath = currentPath.isEmpty() ? asset.getId().toString() : currentPath + "->" + asset.getId();

		// Skip if we've seen this exact path before (prevents cycles)
		if (visitedPaths.contains(newPath)) {
			return;
		}

		// Check for cycles - if current asset is already in the path
		if (currentPath.contains("->" + asset.getId() + "->") || currentPath.startsWith(asset.getId() + "->")) {
			return;
		}

		// Create unique node ID for this instance (asset can appear multiple times)
		String uniqueNodeId = asset.getId().toString();
		if (parentId != null) {
			// Add path hash to make it unique when asset appears multiple times
			uniqueNodeId = asset.getId() + "_" + Math.abs(newPath.hashCode());
		}

		// Add current asset with both unique ID and original asset ID
		allNodes.add(new HierarchyNode(uniqueNodeId, asset.getName(), parentId, asset.getId().toString()));
		visitedPaths.add(newPath);

		// Find all related assets
		final List<Relatable> relatedAssets = relationService.findAllRelatedTo(asset)
				.stream()
				.filter(r -> r.getRelationType() == RelationType.ASSET)
				.toList();

		// Add all related assets as children
		for (Relatable relatedAsset : relatedAssets) {
			Asset childAsset = assetService.findById(relatedAsset.getId()).orElse(null);
			if (childAsset != null) {
				// Check if adding this child would create a cycle
				boolean wouldCreateCycle = newPath.contains("->" + childAsset.getId() + "->") ||
						newPath.startsWith(childAsset.getId() + "->") ||
						newPath.equals(childAsset.getId().toString());

				if (!wouldCreateCycle) {
					addAssetAndChildren(childAsset, uniqueNodeId, allNodes, visitedPaths, depth + 1, newPath);
				}
			}
		}
	}

	private void reorderQuestions(final long id, final boolean backwards) {
        final DPIATemplateQuestion question = dpiaTemplateQuestionService.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        final List<DPIATemplateQuestion> allQuestionsInSection = dpiaTemplateQuestionService.findAll().stream()
            .filter(q -> !q.isDeleted() && q.getDpiaTemplateSection().getId() == question.getDpiaTemplateSection().getId())
            .sorted(sortDPIATemplateQuestionComparator(backwards))
            .toList();
        if (!allQuestionsInSection.isEmpty()) {
            DPIATemplateQuestion last = null;
            for (final DPIATemplateQuestion currentQuestion : allQuestionsInSection) {
                if (last != null && currentQuestion.getId() == id) {
                    final Long newKey = last.getSortKey();
                    last.setSortKey(currentQuestion.getSortKey());
                    currentQuestion.setSortKey(newKey);
                    dpiaTemplateQuestionService.save(last);
                    dpiaTemplateQuestionService.save(currentQuestion);
                    break;
                }
                last = currentQuestion;
            }
        }

    }

    private static Comparator<DPIATemplateQuestion> sortDPIATemplateQuestionComparator(final boolean backwards) {
        final Comparator<DPIATemplateQuestion> comparator = Comparator.comparing(DPIATemplateQuestion::getSortKey);
        return backwards ? comparator.reversed() : comparator;
    }

    private void reorderSections(final long id, final boolean backwards) {
        final List<DPIATemplateSection> allSections = dpiaTemplateSectionService.findAll().stream()
            .sorted(sortDPIATemplateSectionComparator(backwards))
            .toList();
        if (!allSections.isEmpty()) {
            DPIATemplateSection last = null;
            for (final DPIATemplateSection currentSection : allSections) {
                if (last != null && currentSection.getId() == id) {
                    final Long newKey = last.getSortKey();
                    last.setSortKey(currentSection.getSortKey());
                    currentSection.setSortKey(newKey);
                    dpiaTemplateSectionService.save(last);
                    dpiaTemplateSectionService.save(currentSection);
                    break;
                }
                last = currentSection;
            }
        }

    }

    private static Comparator<DPIATemplateSection> sortDPIATemplateSectionComparator(final boolean backwards) {
        final Comparator<DPIATemplateSection> comparator = Comparator.comparing(DPIATemplateSection::getSortKey);
        return backwards ? comparator.reversed() : comparator;
    }

    private void canSetDPIASectionFieldGuard(final String fieldName) {
        if (!(fieldName.equals("hasOptedOut"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private void canSetFieldGuard(final String fieldName) {
        if (!(fieldName.equals("threatAssessmentOptOut") ||
            fieldName.equals("threatAssessmentOptOutReason") ||
            fieldName.equals("dpiaOptOutReason") ||
            fieldName.equals("dpiaOptOut") ||
            fieldName.equals("tiaOptOut") ||
            fieldName.equals("tiaOptOutReason") ||
            fieldName.equals("tiaLink"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private void canSetFieldDPIAScreeningGuard(final String fieldName) {
        if (!(fieldName.equals("consequenceLink"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

	@GetMapping("export-metadata")
	@RequireReadOwnerOnly
	public ExportMetadataDTO getExportMetadata() {
		return excelExportHelperService.getMetadata(AssetDTO.class);
	}

	@PostMapping("export-entities")
	@RequireReadOwnerOnly
	public List<EntityListItemDTO> getEntitiesForExport(@RequestBody EntityListRequest request) {
		User user = securityUserService.getCurrentUserOrThrow();
		Page<AssetGrid> assets = assetService.getAssets(
				null,
				"ASC",
				request.getFilters(),
				0,
				Integer.MAX_VALUE,
				user
		);

		return excelExportHelperService.toEntityListItems(
				assets.getContent(),
				AssetGrid::getId,
				AssetGrid::getName
		);
	}

	@PostMapping("export-custom")
	@RequireReadOwnerOnly
	public void exportCustom(
			@RequestBody ExcelExportRequest request,
			HttpServletResponse response
	) throws IOException {
		User user = securityUserService.getCurrentUserOrThrow();
		List<Long> ids = request.getSelectedIds().stream()
				.map(Long::parseLong)
				.toList();
		List<AssetGrid> assetGrids = assetService.findByIds(ids, user);

		if (assetGrids.isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}

		excelExportHelperService.exportEntitiesWithTags(
				assetGrids,
				AssetDTO.class,
				mapper::toDTO,
				assetService::findTagsByEntityIds,
				AssetGrid::getId,
				request,
				response
		);
	}
}
