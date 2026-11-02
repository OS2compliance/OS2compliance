package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.RelationEO;
import dk.digitalidentity.model.api.ResponsibilityEO;
import dk.digitalidentity.model.api.ResponsibilityTransferEO;
import dk.digitalidentity.model.api.ResponsibilityTransferResultEO;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.service.ResponsibilityTransferService;
import dk.digitalidentity.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1")
@Tag(name = "Responsibilities resource")
@RequiredArgsConstructor
public class ResponsibilityApiController {
	private final UserService userService;
	private final ResponsibilityTransferService responsibilityTransferService;

	@Operation(summary = "List what a user is responsible for", description = "Lists the assets, documents, registers, standard sections, suppliers, tasks and risk assessments the user is responsible for, which are the kinds whose responsibility can be transferred. The user can be inactive.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "What the user is responsible for"),
			@ApiResponse(responseCode = "404", description = "User not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "users/{uuid}/responsibilities", produces = "application/json")
	public List<ResponsibilityEO> list(@PathVariable final String uuid) {
		userService.findByUuidIncludingInactive(uuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		return responsibilityTransferService.findTransferable(uuid).stream()
				.map(ResponsibilityApiController::toEO)
				.toList();
	}

	@Operation(summary = "Transfer responsibility from one user to another", description = "The same transfer as in the user interface. The user who gives up the responsibility is replaced by the user who takes it over, and nobody else loses it, also for tasks. Everything the user is responsible for is transferred unless relatableIds says which. The answer shows what was transferred and what was skipped and why, for example resources the user is not responsible for. Left out means everything the user is responsible for. An empty list transfers nothing")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "What was transferred and what was skipped"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "responsibilities/transfer", produces = "application/json", consumes = "application/json")
	public ResponsibilityTransferResultEO transfer(@Valid @RequestBody final ResponsibilityTransferEO transferEO) {
		if (transferEO.getTransferFrom().equals(transferEO.getTransferTo())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The responsibility cannot be transferred to the same user");
		}
		userService.findByUuidIncludingInactive(transferEO.getTransferFrom())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user to transfer from was not found"));
		final User target = userService.findByUuid(transferEO.getTransferTo())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user to transfer to was not found or is not active"));

		// Only a missing list means everything, so an empty list is not a way to transfer everything by accident
		final boolean everything = transferEO.getRelatableIds() == null;
		final List<Long> ids = everything
				? responsibilityTransferService.findTransferable(transferEO.getTransferFrom()).stream().map(Relatable::getId).toList()
				: transferEO.getRelatableIds();

		final ResponsibilityTransferService.TransferResult result = responsibilityTransferService.transfer(transferEO.getTransferFrom(), target, ids);
		return ResponsibilityTransferResultEO.builder()
				.transferred(result.transferred().stream().map(ResponsibilityApiController::toEO).toList())
				.skipped(result.skipped().stream()
						.map(skipped -> ResponsibilityTransferResultEO.Skipped.builder().id(skipped.id()).reason(skipped.reason()).build())
						.toList())
				.build();
	}

	private static ResponsibilityEO toEO(final Relatable relatable) {
		return ResponsibilityEO.builder()
				.id(relatable.getId())
				.type(RelationEO.Type.valueOf(relatable.getRelationType().name()))
				.name(relatable.getName())
				.build();
	}
}
