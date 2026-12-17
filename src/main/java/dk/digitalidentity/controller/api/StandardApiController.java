package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.mapping.StandardApiMapper;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.StandardCreateEO;
import dk.digitalidentity.model.api.StandardEO;
import dk.digitalidentity.model.api.StandardSectionEO;
import dk.digitalidentity.model.api.StandardSectionTextEO;
import dk.digitalidentity.model.api.StandardSectionUpdateEO;
import dk.digitalidentity.model.api.StandardUpdateEO;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.service.StandardSectionService;
import dk.digitalidentity.service.StandardStructureService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(value = "/api/v1/standards")
@Tag(name = "Standards resource")
@RequiredArgsConstructor
public class StandardApiController {
	private final StandardTemplateDao standardTemplateDao;
	private final StandardTemplateSectionDao standardTemplateSectionDao;
	private final StandardSectionService standardSectionService;
	private final StandardApiMapper standardMapper;
	private final UserService userService;
	private final StandardStructureService standardStructureService;

	@Operation(summary = "List all standards", description = "Ordered by name. The sections are not included, fetch a single standard to get them.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All standards"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public List<StandardEO> list() {
		return standardTemplateDao.findAll().stream()
				.sorted(Comparator.comparing(StandardTemplate::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)).thenComparing(StandardTemplate::getIdentifier))
				.map(template -> toEO(template, false))
				.toList();
	}

	@Operation(summary = "Fetch a standard with its groups and sections")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a standard"),
			@ApiResponse(responseCode = "404", description = "Standard not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}", produces = "application/json")
	public StandardEO read(@PathVariable final String identifier) {
		return toEO(findStandard(identifier), true);
	}

	@Operation(summary = "Create a standard", description = "Creates a standard that is made by the organisation. It has no groups or sections yet. Standards have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created standard"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "A standard with the identifier already exists", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public StandardEO create(@Valid @RequestBody final StandardCreateEO standardCreateEO) {
		if (standardTemplateDao.existsById(standardCreateEO.getIdentifier())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "A standard with the identifier '" + standardCreateEO.getIdentifier() + "' already exists");
		}
		final StandardTemplate template = StandardTemplate.builder()
				.identifier(standardCreateEO.getIdentifier())
				.name(standardCreateEO.getName())
				.supporting(true)
				.standardTemplateSections(new ArrayList<>())
				.build();
		return toEO(standardTemplateDao.save(template), true);
	}

	@Operation(summary = "Update a standard", description = "Replaces the name. Only standards that the organisation has made can be changed.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final String identifier, @Valid @RequestBody final StandardUpdateEO standardUpdateEO) {
		final StandardTemplate template = findStandard(identifier);
		requireSupporting(template);
		template.setName(standardUpdateEO.getName());
		standardTemplateDao.save(template);
	}

	@Operation(summary = "Delete a standard", description = "Only standards that the organisation has made can be deleted, and only when they have no groups or sections left, so nothing is deleted by accident.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "The standard comes with OS2compliance", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "The standard still has groups or sections", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{identifier}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final String identifier) {
		final StandardTemplate template = findStandard(identifier);
		requireSupporting(template);
		if (template.getStandardTemplateSections() != null && !template.getStandardTemplateSections().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The standard still has groups and sections, delete them first");
		}
		standardTemplateDao.delete(template);
	}

	@Operation(summary = "Fetch a section of a standard")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a section"),
			@ApiResponse(responseCode = "404", description = "Standard or section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{identifier}/sections/{sectionIdentifier}", produces = "application/json")
	public StandardSectionEO readSection(@PathVariable final String identifier, @PathVariable final String sectionIdentifier) {
		return toEO(findSection(identifier, sectionIdentifier));
	}

	@Operation(summary = "Update how the organisation lives up to a section", description = "Updates the status, whether the section is selected, the responsible user and the descriptions. Works on every standard, also the ones that come with OS2compliance. The client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. status and selected are required, and the other fields that are left out are cleared. The text and the order of the section are not changed here. Groups of standards that the organisation has made cannot be updated, they are only headings. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the section is a group that cannot be updated", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}/sections/{sectionIdentifier}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateSection(@PathVariable final String identifier, @PathVariable final String sectionIdentifier,
			@Valid @RequestBody final StandardSectionUpdateEO sectionUpdateEO) {
		final StandardTemplateSection templateSection = findSection(identifier, sectionIdentifier);
		final StandardSection section = templateSection.getStandardSection();
		if (section == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The section is a heading and has no status, selection or responsible user");
		}
		if (section.getVersion() != sectionUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		section.setStatus(StandardSectionStatus.valueOf(sectionUpdateEO.getStatus().name()));
		section.setSelected(sectionUpdateEO.getSelected());
		section.setResponsibleUser(sectionUpdateEO.getResponsibleUser() == null ? null : Optional.ofNullable(sectionUpdateEO.getResponsibleUser().getUuid())
				.flatMap(userService::findByUuid)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible user not found")));
		section.setReason(sectionUpdateEO.getReason());
		section.setDescription(sectionUpdateEO.getDescription());
		section.setNsisPractice(sectionUpdateEO.getNsisPractice());
		section.setNsisSmart(sectionUpdateEO.getNsisSmart());
		ApiProperties.replace(section, sectionUpdateEO.getProperties(), java.util.Set.of());
		standardSectionService.save(section);
	}

	@Operation(summary = "Change the text of a section", description = "Replaces the text of a section of a standard that the organisation has made, and the name of the section follows its text. The text of the sections of the standards that come with OS2compliance cannot be changed, and neither can the text of a group, which is changed through the group.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the text cannot be changed", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Standard or section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{identifier}/sections/{sectionIdentifier}/text", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateSectionText(@PathVariable final String identifier, @PathVariable final String sectionIdentifier, @Valid @RequestBody final StandardSectionTextEO textEO) {
		final StandardTemplate standard = findStandard(identifier);
		final StandardTemplateSection templateSection = findSection(identifier, sectionIdentifier);
		if (!standard.isSupporting()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The text of the sections of a standard that comes with OS2compliance cannot be changed");
		}
		if (templateSection.getStandardSection() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The text of a group is changed through the group");
		}
		standardStructureService.changeText(templateSection, textEO.getText());
	}

	private StandardTemplate findStandard(final String identifier) {
		return Optional.ofNullable(standardTemplateDao.findByIdentifier(identifier))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Standard not found"));
	}

	private StandardTemplateSection findSection(final String standardIdentifier, final String sectionIdentifier) {
		findStandard(standardIdentifier);
		final StandardTemplateSection section = standardTemplateSectionDao.findById(sectionIdentifier)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
		StandardTemplateSection root = section;
		while (root.getParent() != null) {
			root = root.getParent();
		}
		if (root.getStandardTemplate() == null || !root.getStandardTemplate().getIdentifier().equals(standardIdentifier)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The section does not belong to the standard");
		}
		return section;
	}

	private static void requireSupporting(final StandardTemplate template) {
		if (!template.isSupporting()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The standard comes with OS2compliance and cannot be changed or deleted");
		}
	}

	private StandardEO toEO(final StandardTemplate template, final boolean withSections) {
		final List<StandardSectionEO> sections = new ArrayList<>();
		if (withSections && template.getStandardTemplateSections() != null) {
			template.getStandardTemplateSections().stream()
					.sorted(Comparator.comparingInt(StandardTemplateSection::getSortKey))
					.forEach(root -> collect(root, sections));
		}
		return StandardEO.builder()
				.identifier(template.getIdentifier())
				.name(template.getName())
				.supporting(template.isSupporting())
				.sections(withSections ? sections : null)
				.build();
	}

	// Each section is followed by its own sections, so the list reads like the standard
	private void collect(final StandardTemplateSection section, final List<StandardSectionEO> result) {
		result.add(toEO(section));
		section.getChildren().stream()
				.sorted(Comparator.comparingInt(StandardTemplateSection::getSortKey))
				.forEach(child -> collect(child, result));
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
