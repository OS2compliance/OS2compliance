package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.model.api.ChoiceListEO;
import dk.digitalidentity.model.api.ChoiceListValueEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.service.ChoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

import java.util.Comparator;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/choice-lists")
@Tag(name = "Choice lists resource")
@RequiredArgsConstructor
public class ChoiceListApiController {
	private final ChoiceListDao choiceListDao;
	private final ChoiceService choiceService;

	@Operation(summary = "List all choice lists", description = "The values are not included, fetch a single list to get them. The lists belong to OS2compliance and cannot be created, changed or deleted, but the values of customizable lists can.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All choice lists"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<ChoiceListEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		final var result = choiceListDao.findAll(PageRequest.of(page, pageSize, Sort.by("id")));
		return PageEO.<ChoiceListEO>builder()
				.content(result.getContent().stream().map(list -> toEO(list, false)).toList())
				.count(result.getNumberOfElements())
				.totalCount(result.getTotalElements())
				.totalPages(result.getTotalPages())
				.page(result.getNumber())
				.build();
	}

	@Operation(summary = "Fetch a choice list with its values")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a choice list"),
			@ApiResponse(responseCode = "404", description = "Choice list not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}", produces = "application/json")
	public ChoiceListEO read(@PathVariable final String identifier) {
		return toEO(findList(identifier), true);
	}

	@Operation(summary = "Fetch a value of a choice list")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a value"),
			@ApiResponse(responseCode = "404", description = "Choice list or value not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}/values/{valueId}", produces = "application/json")
	public ChoiceListValueEO readValue(@PathVariable final String identifier, @PathVariable final Long valueId) {
		return toEO(findValue(findList(identifier), valueId));
	}

	@Operation(summary = "Create a value in a choice list", description = "Only possible in customizable lists. The value can be changed and deleted afterwards. Values have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created value"),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the list is not customizable", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Choice list not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A value with the identifier already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "{identifier}/values", produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public ChoiceListValueEO createValue(@PathVariable final String identifier, @Valid @RequestBody final ChoiceListValueEO valueEO) {
		final ChoiceList list = findList(identifier);
		final String valueIdentifier = StringUtils.hasText(valueEO.getIdentifier())
				? valueEO.getIdentifier()
				: list.getIdentifier() + "-" + UUID.randomUUID();
		return toEO(choiceService.createValue(list, valueIdentifier, valueEO.getCaption(), valueEO.getDescription()));
	}

	@Operation(summary = "Update a value of a choice list", description = "Replaces the caption and the description, so a description that is left out is cleared. Every value in a customizable list can be changed, also the ones that come with OS2compliance, like on the admin page. The identifier cannot be changed, so it is either left out or the same as before.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the value cannot be changed", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Choice list or value not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}/values/{valueId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateValue(@PathVariable final String identifier, @PathVariable final Long valueId, @Valid @RequestBody final ChoiceListValueEO valueEO) {
		final ChoiceList list = findList(identifier);
		ChoiceService.requireCustomizable(list);
		final ChoiceValue value = findValue(list, valueId);
		if (StringUtils.hasText(valueEO.getIdentifier()) && !valueEO.getIdentifier().equals(value.getIdentifier())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The identifier of a value cannot be changed");
		}
		choiceService.updateValue(list, value, valueEO.getCaption(), valueEO.getDescription());
	}

	@Operation(summary = "Delete a value of a choice list", description = "Only editable values in customizable lists can be deleted. A value that is in use by something that points at it in the database cannot be deleted. Values that are only referred to by their identifier, such as the GDPR choices of a register, are not detected, so check that a value is not in use before deleting it.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The value cannot be deleted", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Choice list or value not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The value is in use", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{identifier}/values/{valueId}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteValue(@PathVariable final String identifier, @PathVariable final Long valueId) {
		final ChoiceList list = findList(identifier);
		ChoiceService.requireCustomizable(list);
		choiceService.deleteValue(list, findValue(list, valueId));
	}

	private ChoiceList findList(final String identifier) {
		return choiceListDao.findByIdentifier(identifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Choice list not found"));
	}

	private ChoiceValue findValue(final ChoiceList list, final Long valueId) {
		return choiceService.findValueInList(list, valueId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Value not found in the choice list"));
	}

	private static ChoiceListEO toEO(final ChoiceList list, final boolean withValues) {
		return ChoiceListEO.builder()
				.identifier(list.getIdentifier())
				.name(list.getName())
				.multiSelect(list.getMultiSelect())
				.customizable(list.isCustomizable())
				.values(withValues
						? list.getValues().stream().sorted(Comparator.comparing(ChoiceValue::getIdentifier)).map(ChoiceListApiController::toEO).toList()
						: null)
				.build();
	}

	private static ChoiceListValueEO toEO(final ChoiceValue value) {
		return ChoiceListValueEO.builder()
				.id(value.getId())
				.identifier(value.getIdentifier())
				.caption(value.getCaption())
				.description(value.getDescription())
				.editable(value.isEditable())
				.childListIdentifier(value.getChildListIdentifier())
				.limitLower(value.getLimitLower())
				.limitUpper(value.getLimitUpper())
				.build();
	}
}
