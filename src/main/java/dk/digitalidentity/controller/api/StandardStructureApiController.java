package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.mapping.StandardApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.StandardGroupWriteEO;
import dk.digitalidentity.model.api.StandardSectionCreateEO;
import dk.digitalidentity.model.api.StandardSectionEO;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.service.StandardStructureService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping(value = "/api/v1/standards/{identifier}")
@Tag(name = "Standard structure resource")
@RequiredArgsConstructor
public class StandardStructureApiController {
	private static final int MAX_NUMBER_DIGITS = 9;
	private static final int MAX_IDENTIFIER_ATTEMPTS = 100;
	private static final Pattern TRAILING_NUMBER = Pattern.compile("(\\d+)$");

	private final StandardTemplateDao standardTemplateDao;
	private final StandardTemplateSectionDao standardTemplateSectionDao;
	private final StandardApiMapper standardMapper;
	private final StandardStructureService standardStructureService;

	@Operation(summary = "Create a group in a standard", description = "Only standards that the organisation has made can be changed. The identifier of the group is made from the identifier of the standard and the number.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created group"),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A group with the number already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "groups", produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public StandardSectionEO createGroup(@PathVariable final String identifier, @Valid @RequestBody final StandardGroupWriteEO groupEO) {
		final StandardTemplate template = findSupportingStandard(identifier);
		return toEO(standardStructureService.createGroup(template, groupEO.getNumber(), groupEO.getText()));
	}

	@Operation(summary = "Update a group", description = "Replaces the number and the text. A new number gives the sections of the group new numbers that start with it, and the names of the sections follow.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or group not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Another group has the number", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "groups/{groupIdentifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateGroup(@PathVariable final String identifier, @PathVariable final String groupIdentifier, @Valid @RequestBody final StandardGroupWriteEO groupEO) {
		final StandardTemplate template = findSupportingStandard(identifier);
		standardStructureService.updateGroup(template, findGroup(template, groupIdentifier), groupEO.getNumber(), groupEO.getText());
	}

	@Operation(summary = "Delete a group", description = "Only an empty group can be deleted, so nothing is deleted by accident. Delete its sections first.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or group not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The group still has sections", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "groups/{groupIdentifier}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteGroup(@PathVariable final String identifier, @PathVariable final String groupIdentifier) {
		final StandardTemplate template = findSupportingStandard(identifier);
		final StandardTemplateSection group = findGroup(template, groupIdentifier);
		// The user interface deletes everything under a group, but a call to the API has no dialog that asks first
		if (!group.getChildren().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The group still has sections, delete them first");
		}
		standardStructureService.deleteGroup(group);
	}

	@Operation(summary = "Create a section in a group", description = "The section is placed last in the group. It is selected and its status is in progress, like in the user interface. Use the update of the section to change the rest.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created section"),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or group not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The section could not be created, try again", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "groups/{groupIdentifier}/sections", produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public StandardSectionEO createSection(@PathVariable final String identifier, @PathVariable final String groupIdentifier,
			@Valid @RequestBody final StandardSectionCreateEO sectionEO) {
		final StandardTemplate template = findSupportingStandard(identifier);
		return toEO(standardStructureService.createSection(findGroup(template, groupIdentifier), sectionEO.getText()));
	}

	@Operation(summary = "Delete a section", description = "Deletes the section and its relations, and gives the sections after it new numbers so there are no holes. Only sections of standards that the organisation has made can be deleted.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "sections/{sectionIdentifier}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteSection(@PathVariable final String identifier, @PathVariable final String sectionIdentifier) {
		final StandardTemplate template = findSupportingStandard(identifier);
		standardStructureService.deleteSection(findSectionOfGroup(template, sectionIdentifier));
	}

	@Operation(summary = "Reorder the sections of a group", description = "The body is the identifiers of all the sections of the group in the new order. They are numbered 1, 2, 3 and so on in that order, and the names of the sections follow. Only sections of standards that the organisation has made can be reordered.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The list is not every section of the group exactly once, or the standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or group not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "groups/{groupIdentifier}/sections/reorder", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reorderSections(@PathVariable final String identifier, @PathVariable final String groupIdentifier, @RequestBody final List<String> identifiers) {
		final StandardTemplate template = findSupportingStandard(identifier);
		standardStructureService.reorderSections(findGroup(template, groupIdentifier), identifiers);
	}

	private StandardTemplate findSupportingStandard(final String identifier) {
		final StandardTemplate template = standardTemplateDao.findByIdentifier(identifier);
		if (template == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found");
		}
		if (!template.isSupporting()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The structure of a standard that comes with OS2compliance cannot be changed");
		}
		return template;
	}

	private StandardTemplateSection findGroup(final StandardTemplate template, final String groupIdentifier) {
		return standardTemplateSectionDao.findById(groupIdentifier)
				.filter(section -> section.getParent() == null
						&& section.getStandardTemplate() != null
						&& section.getStandardTemplate().getIdentifier().equals(template.getIdentifier()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found in the standard"));
	}

	private StandardTemplateSection findSectionOfGroup(final StandardTemplate template, final String sectionIdentifier) {
		return standardTemplateSectionDao.findById(sectionIdentifier)
				.filter(section -> section.getParent() != null
						&& section.getParent().getParent() == null
						&& section.getParent().getStandardTemplate() != null
						&& section.getParent().getStandardTemplate().getIdentifier().equals(template.getIdentifier()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found in the standard"));
	}

	private StandardSectionEO toEO(final StandardTemplateSection templateSection) {
		final StandardSection section = templateSection.getStandardSection();
		final StandardSectionEO eo = section == null ? new StandardSectionEO() : standardMapper.toEO(section);
		eo.setIdentifier(templateSection.getIdentifier());
		eo.setParentIdentifier(templateSection.getParent() == null ? null : templateSection.getParent().getIdentifier());
		eo.setNumber(templateSection.getSection());
		eo.setText(templateSection.getDescription());
		eo.setSecurityLevel(templateSection.getSecurityLevel());
		eo.setSortKey(templateSection.getSortKey());
		return eo;
	}
}
