package dk.digitalidentity.controller.rest;

import dk.digitalidentity.dao.StandardSectionDao;
import dk.digitalidentity.dao.StandardTemplateDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.exception.StandardStructureException;
import dk.digitalidentity.model.dto.enums.SetFieldStandardType;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.annotations.crud.RequireCreateOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireDeleteOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAllOrUser;
import dk.digitalidentity.security.annotations.sections.RequireStandard;
import dk.digitalidentity.security.annotations.crud.RequireDeleteAllOrUser;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.StandardStructureService;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("rest/standards")
@RequireStandard
@RequiredArgsConstructor
public class StandardRestController {
    private final StandardSectionDao standardSectionDao;
    private final UserDao userDao;
    private final RelationService relationService;
	private final StandardTemplateSectionDao standardTemplateSectionDao;
	private final StandardTemplateDao standardTemplateDao;
	private final StandardStructureService standardStructureService;

	/** Afviser absurd store kald foer de rammer findAllById; gruppens faktiske stoerrelse tjekkes bagefter. */
	private static final int MAX_REORDER_SECTIONS = 1000;

	record SetFieldDTO(@NotNull SetFieldStandardType setFieldType, @NotNull String value) {}
	@RequireUpdateAllOrUser
    @PostMapping("{templateIdentifier}/supporting/standardsection/{id}")
    public ResponseEntity<HttpStatus> setField(@PathVariable final String templateIdentifier, @PathVariable final long id, @Valid @RequestBody final SetFieldDTO dto) {
        final StandardSection standardSection = standardSectionDao.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        switch (dto.setFieldType()) {
            case RESPONSIBLE -> handleResponsibleUser(standardSection, dto.value());
            case STATUS -> standardSection.setStatus(StandardSectionStatus.valueOf(dto.value()));
            case REASON -> standardSection.setReason(dto.value());
            case DESCRIPTION -> standardSection.setDescription(dto.value());
            case SELECTED -> standardSection.setSelected(Boolean.parseBoolean(dto.value()));
            case NSIS_PRACTICE -> standardSection.setNsisPractice(dto.value());
            case NSIS_SMART -> standardSection.setNsisSmart(dto.value());
        }

        standardSectionDao.save(standardSection);

        return new ResponseEntity<>(HttpStatus.OK);
    }

    record StandardSectionRecord(Long id, String description, Long[] documents, Long[] relations, StandardSectionStatus status){}
	@RequireCreateOwnerOnly
    @Transactional
    @PostMapping(value = "save", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> save(@RequestBody StandardSectionRecord record) {
        final StandardSection section = standardSectionDao.findById(record.id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if(section.getResponsibleUser() != null &&  section.getResponsibleUser().getUuid().equals(SecurityUtil.getPrincipalUuid())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        final HashSet<Long> combinedRelations = new HashSet<>();
        if (record.documents != null) {
            combinedRelations.addAll(List.of(record.documents));
        }
        if (record.relations != null) {
            combinedRelations.addAll(List.of(record.relations));
        }
        relationService.setRelationsAbsolute(section, combinedRelations);
        section.setStatus(record.status);
        section.setDescription(record.description);

        return new ResponseEntity<>(HttpStatus.OK);
    }

	@RequireDeleteAllOrUser
	@Transactional
	@PostMapping("/section/delete/{identifier}")
	public ResponseEntity<?> deleteSection(@PathVariable(name = "identifier") final String identifier) {
		StandardTemplateSection template = standardTemplateSectionDao.findById(identifier).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		standardStructureService.deleteSection(template);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@RequireUpdateAllOrUser
	@Transactional
	@PostMapping("{templateIdentifier}/section/reorder")
	public ResponseEntity<?> reorderSections(@PathVariable(name = "templateIdentifier") final String templateIdentifier,
			@RequestBody final List<String> identifiers) {
		if (identifiers == null || identifiers.isEmpty() || identifiers.size() > MAX_REORDER_SECTIONS) {
			return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
		}
		// Færre fundne end sendt = ukendte identifiere eller dubletter; findAllById er distinkt.
		List<StandardTemplateSection> sections = standardTemplateSectionDao.findAllById(identifiers);
		if (sections.size() != identifiers.size()) {
			return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
		}
		StandardTemplateSection parent = sections.get(0).getParent();
		if (parent == null) {
			return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
		}
		// Uden denne kunne et kald omdøbe de indbyggede ISO 27001-punkter, hvis navne bruges i
		// relationer, opgaver, rapporter og global søgning.
		StandardTemplate template = parent.getStandardTemplate();
		if (template == null || !template.getIdentifier().equals(templateIdentifier) || !template.isSupporting()) {
			return new ResponseEntity<>(HttpStatus.FORBIDDEN);
		}
		try {
			standardStructureService.reorderSections(parent, identifiers);
		} catch (final StandardStructureException e) {
			return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
		}
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@Transactional
	@RequireDeleteAllOrUser
	@PostMapping("/header/delete/{identifier}")
	public ResponseEntity<HttpStatus> deleteHeader(@PathVariable(name = "identifier") final String identifier) {
		StandardTemplateSection section = standardTemplateSectionDao.findById(identifier).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		standardStructureService.deleteGroup(section);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@Transactional
	@RequireDeleteAllOrUser
	@PostMapping("/delete/{id}")
	public ResponseEntity<HttpStatus> deleteStandard(@PathVariable(name = "id") final String id) {
		StandardTemplate template = standardTemplateDao.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		standardTemplateDao.delete(template);
		return new ResponseEntity<>(HttpStatus.OK);
	}

    private void handleResponsibleUser(final StandardSection standardSection, final String value) {
        if(value.isEmpty()) {
            standardSection.setResponsibleUser(null);
            return;
        }
        final User user = userDao.findById(value).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
        standardSection.setResponsibleUser(user);
    }
}
