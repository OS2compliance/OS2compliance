package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.AssetMapper;
import dk.digitalidentity.model.api.AssetOversightCreateEO;
import dk.digitalidentity.model.api.AssetOversightEO;
import dk.digitalidentity.model.api.ChoiceValueEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetOversight;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.ColorStatus;
import dk.digitalidentity.model.entity.enums.NextInspection;
import dk.digitalidentity.service.AssetOversightService;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(value = "/api/v1/assets/{id}/oversights")
@Tag(name = "Asset oversight resource")
@RequiredArgsConstructor
public class AssetOversightApiController {
	private static final String SUPERVISION_MODEL_LIST = "supervision-model";
	private static final int LINK_MAX_LENGTH = 1024;

	private final AssetService assetService;
	private final AssetOversightService assetOversightService;
	private final UserService userService;
	private final ApiChoiceValues apiChoiceValues;
	private final AssetMapper assetMapper;

	@Operation(summary = "List the oversights of an asset", description = "The oversights (tilsyn) that have been carried out on the asset, the newest first")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The oversights"),
			@ApiResponse(responseCode = "404", description = "Asset not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<AssetOversightEO> list(@PathVariable final Long id) {
		return findAsset(id).getAssetOversights().stream()
				.sorted(Comparator.comparing(AssetOversight::getCreationDate, Comparator.nullsLast(Comparator.reverseOrder()))
						.thenComparing(AssetOversight::getId, Comparator.reverseOrder()))
				.map(this::toEO)
				.toList();
	}

	@Operation(summary = "Register an oversight carried out on an asset", description = "Works like carrying out an oversight (tilsyn) in the user interface. The oversight is saved on the asset. The next oversight date of the asset is set to newInspectionDate when the oversight frequency is DATE, to the creation date plus the interval for interval frequencies, and cleared for frequency DBS or no frequency. The oversight task of the asset, if it has one, is completed with a log that carries the status and the conclusion, and gets the new date, if any, as its next deadline. Use this instead of completing the oversight task, which would log the task without registering an oversight. The responsibleUser is written on the oversight and the log.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The registered oversight"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Asset not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public AssetOversightEO create(@PathVariable final Long id, @Valid @RequestBody final AssetOversightCreateEO createEO) {
		final Asset asset = findAsset(id);
		final User user = Optional.ofNullable(createEO.getResponsibleUser().getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user who carried out the oversight was not found"));
		final ChoiceValue supervisionModel = createEO.getSupervisionModel() == null ? asset.getSupervisoryModel()
				: apiChoiceValues.find(SUPERVISION_MODEL_LIST, createEO.getSupervisionModel().getIdentifier(),
						"The supervision model is not a value of the choice list " + SUPERVISION_MODEL_LIST);
		// The user interface only asks for the date when the frequency is DATE, elsewhere it is computed or left empty on purpose
		final boolean fixedDate = asset.getNextInspection() == NextInspection.DATE;
		if (fixedDate && createEO.getNewInspectionDate() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "newInspectionDate is required when the oversight frequency of the asset is DATE");
		}
		if (!fixedDate && createEO.getNewInspectionDate() != null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "newInspectionDate can only be given when the oversight frequency of the asset is DATE");
		}

		final AssetOversight oversight = new AssetOversight();
		oversight.setResponsibleUser(user);
		oversight.setSupervisionModel(supervisionModel);
		oversight.setConclusion(createEO.getConclusion());
		oversight.setStatus(ColorStatus.valueOf(createEO.getStatus().name()));
		oversight.setDbsLink(createEO.getDbsLink());
		oversight.setInternalDocumentationLink(createEO.getInternalDocumentationLink());
		oversight.setCreationDate(createEO.getCreationDate());
		oversight.setNewInspectionDate(createEO.getNewInspectionDate());
		requireLinkLength("dbsLink", oversight.getDbsLink());
		requireLinkLength("internalDocumentationLink", oversight.getInternalDocumentationLink());
		return toEO(assetOversightService.registerOversight(asset, oversight));
	}

	private Asset findAsset(final Long id) {
		return assetService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset not found"));
	}

	// The entity adds https:// to a link without a scheme, which can push it past the column
	private static void requireLinkLength(final String field, final String link) {
		if (link != null && link.length() > LINK_MAX_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be at most " + LINK_MAX_LENGTH + " characters including https://");
		}
	}

	private AssetOversightEO toEO(final AssetOversight oversight) {
		return AssetOversightEO.builder()
				.id(oversight.getId())
				.responsibleUser(oversight.getResponsibleUser() == null ? null : assetMapper.toEO(oversight.getResponsibleUser()))
				.supervisionModel(oversight.getSupervisionModel() == null ? null
						: ChoiceValueEO.builder().identifier(oversight.getSupervisionModel().getIdentifier()).name(oversight.getSupervisionModel().getCaption()).build())
				.conclusion(oversight.getConclusion())
				.status(oversight.getStatus() == null ? null : AssetOversightEO.Status.valueOf(oversight.getStatus().name()))
				.dbsLink(oversight.getDbsLink())
				.internalDocumentationLink(oversight.getInternalDocumentationLink())
				.creationDate(oversight.getCreationDate())
				.newInspectionDate(oversight.getNewInspectionDate())
				.build();
	}
}
