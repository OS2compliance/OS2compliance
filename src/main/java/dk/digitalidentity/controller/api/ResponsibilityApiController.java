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
import java.util.function.Supplier;
import java.util.stream.Stream;

@RestController
@RequestMapping(value = "/api/v1")
@Tag(name = "Responsibilities resource")
@RequiredArgsConstructor
public class ResponsibilityApiController {
	private final UserService userService;
	private final ResponsibilityTransferService responsibilityTransferService;

	@Operation(summary = "List what a user is responsible for", description = "Lists the assets, documents, registers, standard sections, suppliers, tasks and risk assessments the user is responsible for, which are the kinds whose responsibility can be transferred. An asset where the user is the oversight responsible is listed with the role OVERSIGHT_RESPONSIBLE, and appears twice if the user is also responsible for it in the ordinary sense. The user can be inactive.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "What the user is responsible for"),
			@ApiResponse(responseCode = "404", description = "User not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "users/{uuid}/responsibilities", produces = "application/json")
	public List<ResponsibilityEO> list(@PathVariable final String uuid) {
		userService.findByUuidIncludingInactive(uuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		final Stream<ResponsibilityEO> responsible = responsibilityTransferService.findTransferable(uuid).stream()
				.map(relatable -> toEO(relatable, ResponsibilityEO.Role.RESPONSIBLE));
		final Stream<ResponsibilityEO> oversight = responsibilityTransferService.findOversightTransferable(uuid).stream()
				.map(asset -> toEO(asset, ResponsibilityEO.Role.OVERSIGHT_RESPONSIBLE));
		return Stream.concat(responsible, oversight).toList();
	}

	@Operation(summary = "Transfer responsibility from one user to another", description = "The same transfer as in the user interface. The user who gives up the responsibility is replaced by the user who takes it over, and nobody else loses it, also for tasks. relatableIds names the resources to transfer the ordinary responsibility for, and oversightAssetIds names the assets to transfer the oversight responsibility for. If both are left out, everything the user is responsible for is transferred, oversight responsibility included. If one of them is given, the other one left out transfers nothing, and an empty list transfers nothing. The answer shows what was transferred and what was skipped and why, for example resources the user is not responsible for, or assets whose system owners another API key maintains. Each entry carries its role.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "What was transferred and what was skipped"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "responsibilities/transfer", produces = "application/json", consumes = "application/json")
	public ResponsibilityTransferResultEO transfer(@Valid @RequestBody final ResponsibilityTransferEO transferEO) {
		final String transferFrom = transferEO.getTransferFrom();
		if (transferFrom.equals(transferEO.getTransferTo())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The responsibility cannot be transferred to the same user");
		}
		userService.findByUuidIncludingInactive(transferFrom)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user to transfer from was not found"));
		final User target = userService.findByUuid(transferEO.getTransferTo())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The user to transfer to was not found or is not active"));

		// Only when both lists are missing does the request mean everything, so a list is never a way to transfer more than it names
		final boolean everything = transferEO.getRelatableIds() == null && transferEO.getOversightAssetIds() == null;
		final List<Long> relatableIds = resolveIds(transferEO.getRelatableIds(), everything,
				() -> responsibilityTransferService.findTransferable(transferFrom).stream().map(Relatable::getId).toList());
		final List<Long> oversightAssetIds = resolveIds(transferEO.getOversightAssetIds(), everything,
				() -> responsibilityTransferService.findOversightTransferable(transferFrom).stream().map(Relatable::getId).toList());

		final ResponsibilityTransferService.TransferResult result = responsibilityTransferService.transfer(transferFrom, target, relatableIds, oversightAssetIds);
		final Stream<ResponsibilityEO> transferred = result.transferred().stream()
				.map(relatable -> toEO(relatable, ResponsibilityEO.Role.RESPONSIBLE));
		final Stream<ResponsibilityEO> oversightTransferred = result.oversightTransferred().stream()
				.map(asset -> toEO(asset, ResponsibilityEO.Role.OVERSIGHT_RESPONSIBLE));
		return ResponsibilityTransferResultEO.builder()
				.transferred(Stream.concat(transferred, oversightTransferred).toList())
				.skipped(result.skipped().stream()
						.map(skipped -> ResponsibilityTransferResultEO.Skipped.builder()
								.id(skipped.id())
								.role(ResponsibilityEO.Role.valueOf(skipped.role().name()))
								.reason(skipped.reason())
								.build())
						.toList())
				.build();
	}

	private static List<Long> resolveIds(final List<Long> requested, final boolean everything, final Supplier<List<Long>> all) {
		if (everything) {
			return all.get();
		}
		return requested != null ? requested : List.of();
	}

	private static ResponsibilityEO toEO(final Relatable relatable, final ResponsibilityEO.Role role) {
		return ResponsibilityEO.builder()
				.id(relatable.getId())
				.type(RelationEO.Type.valueOf(relatable.getRelationType().name()))
				.name(relatable.getName())
				.role(role)
				.build();
	}
}
