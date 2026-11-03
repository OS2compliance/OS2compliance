package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.DpiaApiMapper;
import dk.digitalidentity.model.api.AssetReferenceEO;
import dk.digitalidentity.model.api.DpiaCreateEO;
import dk.digitalidentity.model.api.DpiaEO;
import dk.digitalidentity.model.api.DpiaUpdateEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.OrganisationService;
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

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/dpias")
@Tag(name = "DPIAs resource")
@RequiredArgsConstructor
public class DpiaApiController {
	private static final String QUALITY_CHECK_LIST = "dpia-quality-checklist";

	private final DPIAService dpiaService;
	private final DpiaApiMapper dpiaMapper;
	private final AssetService assetService;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final TagService tagService;
	private final ThreatAssessmentService threatAssessmentService;
	private final ApiChoiceValues choiceValues;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch a DPIA")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a DPIA"),
			@ApiResponse(responseCode = "404", description = "DPIA not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public DpiaEO read(@PathVariable final Long id) {
		return dpiaMapper.toEO(findDpia(id));
	}

	@Operation(summary = "List all DPIAs", description = "The result is ordered by id. Sections and screening are separate resources under /dpias/{id}.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All DPIAs"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<DpiaEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		return dpiaMapper.toEO(dpiaService.getPaged(pageSize, page));
	}

	@Operation(summary = "Create a DPIA", description = "Works like creating a DPIA in the user interface: a DPIA gets a screening and a section for every template question that has an answer template, filled in from the data processing of the assets. Sending an externalLink creates an external DPIA instead, which only links to an analysis made elsewhere.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created DPIA"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public DpiaEO create(@Valid @RequestBody final DpiaCreateEO dpiaCreateEO) throws IOException {
		final List<Asset> assets = findAssets(dpiaCreateEO.getAssets());
		final User responsibleUser = findUser(dpiaCreateEO.getResponsibleUser());
		final OrganisationUnit responsibleOu = findOrganisationUnit(dpiaCreateEO.getResponsibleOu());
		final String userUuid = responsibleUser == null ? null : responsibleUser.getUuid();
		final String ouUuid = responsibleOu == null ? null : responsibleOu.getUuid();

		final DPIA dpia = StringUtils.hasText(dpiaCreateEO.getExternalLink())
				? dpiaService.createExternal(assets, dpiaCreateEO.getExternalLink(), dpiaCreateEO.getName(), dpiaCreateEO.getUserUpdatedDate(), userUuid, ouUuid)
				: dpiaService.create(assets, dpiaCreateEO.getName(), dpiaCreateEO.getUserUpdatedDate(), userUuid, ouUuid);
		applyCommonFields(dpiaCreateEO, dpia);
		final DPIA saved = dpiaService.save(dpia);
		// Creating the DPIA touches it again, so its version has to settle before it is returned
		entityManager.flush();
		entityManager.refresh(saved);
		return dpiaMapper.toEO(saved);
	}

	@Operation(summary = "Update a DPIA", description = "Updates a DPIA, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Fields and lists that are left out are cleared, and the name is required. The revision cannot be changed here. The sections and the screening are updated through their own resources. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "DPIA not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final DpiaUpdateEO dpiaUpdateEO) {
		final DPIA dpia = findDpia(id);
		if (dpia.getVersion() != dpiaUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		if (!StringUtils.hasText(dpiaUpdateEO.getName())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The name is required");
		}
		dpia.setName(dpiaUpdateEO.getName());
		if (dpia.isFromExternalSource()) {
			dpia.setExternalLink(dpiaUpdateEO.getExternalLink());
		} else if (StringUtils.hasText(dpiaUpdateEO.getExternalLink())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only external DPIAs have a link");
		}
		dpia.setAssets(findAssets(dpiaUpdateEO.getAssets()));
		dpia.setResponsibleUser(findUser(dpiaUpdateEO.getResponsibleUser()));
		dpia.setResponsibleOu(findOrganisationUnit(dpiaUpdateEO.getResponsibleOu()));
		dpia.setUserUpdatedDate(dpiaUpdateEO.getUserUpdatedDate());
		applyCommonFields(dpiaUpdateEO, dpia);
		dpiaService.save(dpia);
	}

	@Operation(summary = "Delete a DPIA", description = "Deletes the DPIA, its sections, its screening and its relations")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "DPIA not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		dpiaService.delete(findDpia(id).getId());
	}

	private DPIA findDpia(final Long id) {
		return dpiaService.findOptional(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "DPIA not found"));
	}

	private void applyCommonFields(final DpiaCreateEO eo, final DPIA dpia) {
		dpia.setComment(eo.getComment());
		dpia.setConclusion(eo.getConclusion());
		choiceValues.requireIdentifiers(eo.getQualityChecks(), "Quality check identifier is not valid", QUALITY_CHECK_LIST);
		dpia.setChecks(eo.getQualityChecks() == null ? new HashSet<>() : new HashSet<>(eo.getQualityChecks()));
		dpia.setCheckedThreatAssessmentIds(toCheckedThreatAssessmentIds(eo.getCheckedThreatAssessmentIds()));

		dpia.getTags().clear();
		if (eo.getTags() != null) {
			eo.getTags().forEach(tag -> dpia.getTags().add(tagService.findById(tag.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag not found"))));
		}
		ApiProperties.replace(dpia, eo.getProperties(), Set.of());
	}

	// The risk assessments are stored as a comma separated string of IDs
	private String toCheckedThreatAssessmentIds(final List<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return null;
		}
		ids.forEach(id -> threatAssessmentService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Risk assessment not found: " + id)));
		return ids.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
	}

	private List<Asset> findAssets(final List<AssetReferenceEO> references) {
		if (references == null || references.isEmpty()) {
			return new ArrayList<>();
		}
		final Set<Long> ids = references.stream().map(AssetReferenceEO::getId).collect(Collectors.toCollection(LinkedHashSet::new));
		final List<Asset> assets = assetService.findAllById(ids);
		if (assets.size() != ids.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Asset not found");
		}
		return new ArrayList<>(assets);
	}

	private User findUser(final UserWriteEO reference) {
		if (reference == null) {
			return null;
		}
		return Optional.ofNullable(reference.getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible user not found"));
	}

	private OrganisationUnit findOrganisationUnit(final OrganisationUnitEO reference) {
		if (reference == null || !StringUtils.hasText(reference.getUuid())) {
			return null;
		}
		return organisationService.findByUuid(reference.getUuid())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible organisation unit not found"));
	}
}
