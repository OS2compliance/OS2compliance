package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.TiaAcceptEO;
import dk.digitalidentity.model.api.TiaAcceptanceEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.TransferImpactAssessment;
import dk.digitalidentity.model.entity.User;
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

import java.time.LocalDate;
import java.util.Optional;

@RestController
@RequestMapping(value = "/api/v1/assets/{id}/tia")
@Tag(name = "Asset TIA resource")
@RequiredArgsConstructor
public class AssetTiaApiController {
	private final AssetService assetService;
	private final UserService userService;

	@Operation(summary = "Fetch whether the TIA of an asset has been accepted")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The acceptance"),
			@ApiResponse(responseCode = "404", description = "Asset not found, or the asset has no TIA", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public TiaAcceptanceEO read(@PathVariable final Long id) {
		final TransferImpactAssessment tia = findTia(id);
		return TiaAcceptanceEO.builder()
				.accepted(tia.isAccepted())
				.acceptedDate(tia.getAcceptedDate())
				.acceptedByUuid(tia.getAcceptedByUuid())
				.acceptedByName(tia.getAcceptedByName())
				.acceptedComment(tia.getAcceptedComment())
				.build();
	}

	@Operation(summary = "Accept the TIA of an asset", description = "Works like accepting a TIA in the user interface: the date is today, and the TIA is locked for editing. Accepting a TIA that has been accepted already changes nothing, so the date and the user stay as they were.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Asset not found, or the asset has no TIA", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "accept", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void accept(@PathVariable final Long id, @Valid @RequestBody final TiaAcceptEO acceptEO) {
		final TransferImpactAssessment tia = findTia(id);
		final User user = Optional.ofNullable(acceptEO.getAcceptedBy().getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user who accepts the TIA was not found"));
		if (tia.isAccepted()) {
			return;
		}
		tia.setAccepted(true);
		tia.setAcceptedDate(LocalDate.now());
		tia.setAcceptedByUuid(user.getUuid());
		tia.setAcceptedByName(user.getName());
		tia.setAcceptedComment(acceptEO.getComment());
	}

	@Operation(summary = "Remove the acceptance of the TIA of an asset", description = "The TIA can be edited again. It can be sent again without changing anything.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Asset not found, or the asset has no TIA", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "unaccept")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unaccept(@PathVariable final Long id) {
		assetService.removeTiaAcceptance(findTia(id));
	}

	private TransferImpactAssessment findTia(final Long assetId) {
		final Asset asset = assetService.findById(assetId)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset not found"));
		if (asset.getTia() == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The asset has no TIA");
		}
		return asset.getTia();
	}
}
