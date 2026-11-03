package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.TagDetailEO;
import dk.digitalidentity.model.dto.enums.TagColor;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.service.tag.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

@RestController
@RequestMapping(value = "/api/v1/tags")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Tags resource")
@RequiredArgsConstructor
public class TagApiController {
	private final TagService tagService;

	@Operation(summary = "Fetch a tag")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a tag"),
			@ApiResponse(responseCode = "404", description = "Tag not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public TagDetailEO read(@PathVariable final Long id) {
		return toEO(findTag(id));
	}

	@Operation(summary = "List all tags", description = "The result is ordered by id")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All tags"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<TagDetailEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		final var result = tagService.getPaged(pageSize, page);
		return PageEO.<TagDetailEO>builder()
				.content(result.getContent().stream().map(TagApiController::toEO).toList())
				.count(result.getNumberOfElements())
				.totalCount(result.getTotalElements())
				.totalPages(result.getTotalPages())
				.page(result.getNumber())
				.build();
	}

	@Operation(summary = "Create a tag", description = "The value of a tag has to be unique")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created tag"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A tag with the value already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public TagDetailEO create(@Valid @RequestBody final TagDetailEO tagEO) {
		requireUniqueValue(tagEO.getValue(), null);
		final Tag tag = Tag.builder()
				.value(tagEO.getValue())
				.color(toColor(tagEO.getColor()))
				.yearWheel(tagEO.isYearWheel())
				.build();
		return toEO(tagService.create(tag));
	}

	@Operation(summary = "Update a tag", description = "Replaces the tag, so a colour that is left out becomes GREY and yearWheel becomes false. Tags have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Tag not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A tag with the value already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final TagDetailEO tagEO) {
		final Tag existing = findTag(id);
		requireUniqueValue(tagEO.getValue(), existing.getId());
		final Tag updated = Tag.builder()
				.value(tagEO.getValue())
				.color(toColor(tagEO.getColor()))
				.yearWheel(tagEO.isYearWheel())
				.build();
		tagService.update(existing, updated);
	}

	@Operation(summary = "Delete a tag", description = "Deletes the tag, and removes it from everything that has it. That cannot be undone.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Tag not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		tagService.delete(findTag(id));
	}

	private Tag findTag(final Long id) {
		return tagService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tag not found"));
	}

	private void requireUniqueValue(final String value, final Long ownId) {
		tagService.findByValue(value)
				.filter(found -> ownId == null || found.getId() != ownId)
				.ifPresent(found -> {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "A tag with the value '" + value + "' already exists");
				});
	}

	private static TagColor toColor(final TagDetailEO.Color color) {
		return color == null ? TagColor.GREY : TagColor.valueOf(color.name());
	}

	private static TagDetailEO toEO(final Tag tag) {
		final TagColor color = tag.getColor() == null ? TagColor.GREY : tag.getColor();
		return TagDetailEO.builder()
				.id(tag.getId())
				.value(tag.getValue())
				.color(TagDetailEO.Color.valueOf(color.name()))
				.colorHexCode(color.getHexCode())
				.yearWheel(tag.isYearWheel())
				.build();
	}
}
