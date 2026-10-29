package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.DpiaAnswerEO;
import dk.digitalidentity.model.api.DpiaSectionEO;
import dk.digitalidentity.model.api.DpiaSectionsEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIAResponseSection;
import dk.digitalidentity.model.entity.DPIAResponseSectionAnswer;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.service.DPIAResponseSectionAnswerService;
import dk.digitalidentity.service.DPIAResponseSectionService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.DPIATemplateQuestionService;
import dk.digitalidentity.service.DPIATemplateSectionService;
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
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/dpias/{id}/sections")
@Tag(name = "DPIA sections resource")
@RequiredArgsConstructor
public class DpiaSectionsApiController {
	private final DPIAService dpiaService;
	private final DPIATemplateSectionService templateSectionService;
	private final DPIATemplateQuestionService templateQuestionService;
	private final DPIAResponseSectionService responseSectionService;
	private final DPIAResponseSectionAnswerService responseAnswerService;

	@Operation(summary = "Fetch the sections of a DPIA", description = "All sections of the template with the answers the DPIA has given. The questions come from the template, which is set up in OS2compliance. External DPIAs have no sections.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The sections"),
			@ApiResponse(responseCode = "404", description = "DPIA not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public DpiaSectionsEO read(@PathVariable final Long id) {
		final DPIA dpia = findInternalDpia(id);
		final Map<Long, DPIAResponseSection> responses = dpia.getDpiaResponseSections().stream()
				.collect(Collectors.toMap(section -> section.getDpiaTemplateSection().getId(), Function.identity(), (first, second) -> first));
		final List<DpiaSectionEO> sections = templateSectionService.findAll().stream()
				.sorted(Comparator.comparing(DPIATemplateSection::getSortKey, Comparator.nullsLast(Comparator.naturalOrder())))
				.map(section -> toEO(section, responses.get(section.getId())))
				.toList();
		return DpiaSectionsEO.builder().sections(sections).build();
	}

	@Operation(summary = "Replace the sections of a DPIA", description = "Replaces all sections, so a section that is left out is deselected and emptied, like a section nobody has filled in, and an answer that is left out is emptied. selected is required for every section. Use the resource of a single section to change one section. An empty response removes an answer. Answers are cleaned to XHTML like in the user interface.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "DPIA not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final DpiaSectionsEO dpiaSectionsEO) throws IOException {
		final DPIA dpia = findInternalDpia(id);
		final Set<Long> sectionIds = new HashSet<>();
		for (final DpiaSectionEO section : dpiaSectionsEO.getSections() == null ? List.<DpiaSectionEO>of() : dpiaSectionsEO.getSections()) {
			if (section.getSectionId() == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A section needs a sectionId");
			}
			if (!sectionIds.add(section.getSectionId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Section " + section.getSectionId() + " is sent more than once");
			}
			final DPIATemplateSection template = templateSectionService.findById(section.getSectionId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown section " + section.getSectionId()));
			replaceSection(dpia, template, section);
		}
		dpia.getDpiaResponseSections().stream()
				.filter(responseSection -> !sectionIds.contains(responseSection.getDpiaTemplateSection().getId()))
				.forEach(this::clearSection);
	}

	@Operation(summary = "Fetch a section of a DPIA", description = "The section of the template with the answers the DPIA has given")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a section"),
			@ApiResponse(responseCode = "404", description = "DPIA or section not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{sectionId}", produces = "application/json")
	public DpiaSectionEO readSection(@PathVariable final Long id, @PathVariable final Long sectionId) {
		final DPIA dpia = findInternalDpia(id);
		final DPIATemplateSection template = findTemplateSection(sectionId);
		return toEO(template, dpia.getDpiaResponseSections().stream()
				.filter(responseSection -> responseSection.getDpiaTemplateSection().getId() == template.getId())
				.findAny()
				.orElse(null));
	}

	@Operation(summary = "Replace a section of a DPIA", description = "Replaces one section, so selected is required and an answer that is left out is emptied. The sectionId can be left out of the body, since the path gives it. The other sections are not touched. An empty response removes an answer. Answers are cleaned to XHTML like in the user interface.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "DPIA or section not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{sectionId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateSection(@PathVariable final Long id, @PathVariable final Long sectionId, @Valid @RequestBody final DpiaSectionEO sectionEO) throws IOException {
		final DPIA dpia = findInternalDpia(id);
		final DPIATemplateSection template = findTemplateSection(sectionId);
		if (sectionEO.getSectionId() != null && !sectionEO.getSectionId().equals(sectionId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The section in the body is not the one in the path");
		}
		replaceSection(dpia, template, sectionEO);
	}

	private void replaceSection(final DPIA dpia, final DPIATemplateSection template, final DpiaSectionEO section) throws IOException {
		if (section.getSelected() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "selected is required for section " + template.getId());
		}
		final DPIAResponseSection responseSection = findOrCreateResponseSection(dpia, template);
		responseSection.setSelected(section.getSelected());
		replaceAnswers(section, template, responseSection);
	}

	private void replaceAnswers(final DpiaSectionEO section, final DPIATemplateSection template, final DPIAResponseSection responseSection) throws IOException {
		final Set<Long> questionIds = new HashSet<>();
		for (final DpiaAnswerEO answer : section.getAnswers() == null ? List.<DpiaAnswerEO>of() : section.getAnswers()) {
			if (!questionIds.add(answer.getQuestionId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question " + answer.getQuestionId() + " is answered more than once");
			}
			final DPIATemplateQuestion question = templateQuestionService.findById(answer.getQuestionId())
					.filter(found -> !found.isDeleted() && found.getDpiaTemplateSection().getId() == template.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Question " + answer.getQuestionId() + " does not exist in section " + template.getId()));
			final DPIAResponseSectionAnswer stored = findOrCreateAnswer(responseSection, question);
			stored.setResponse(StringUtils.hasText(answer.getResponse()) ? dpiaService.toXHTML(answer.getResponse()) : null);
		}
		// An answer that is left out is emptied
		responseSection.getDpiaResponseSectionAnswers().stream()
				.filter(stored -> !questionIds.contains(stored.getDpiaTemplateQuestion().getId()))
				.forEach(stored -> stored.setResponse(null));
	}

	// A section that has not been filled in is deselected and has no answers
	private void clearSection(final DPIAResponseSection responseSection) {
		responseSection.setSelected(false);
		responseSection.getDpiaResponseSectionAnswers().forEach(answer -> answer.setResponse(null));
	}

	private DPIATemplateSection findTemplateSection(final Long sectionId) {
		return templateSectionService.findById(sectionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
	}

	private void applyAnswers(final DpiaSectionEO section, final DPIATemplateSection template, final DPIAResponseSection responseSection) throws IOException {
		final Set<Long> questionIds = new HashSet<>();
		for (final DpiaAnswerEO answer : section.getAnswers() == null ? List.<DpiaAnswerEO>of() : section.getAnswers()) {
			if (!questionIds.add(answer.getQuestionId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question " + answer.getQuestionId() + " is answered more than once");
			}
			final DPIATemplateQuestion question = templateQuestionService.findById(answer.getQuestionId())
					.filter(found -> !found.isDeleted() && found.getDpiaTemplateSection().getId() == template.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Question " + answer.getQuestionId() + " does not exist in section " + template.getId()));
			final DPIAResponseSectionAnswer stored = findOrCreateAnswer(responseSection, question);
			stored.setResponse(StringUtils.hasText(answer.getResponse()) ? dpiaService.toXHTML(answer.getResponse()) : null);
		}
	}

	private DPIAResponseSection findOrCreateResponseSection(final DPIA dpia, final DPIATemplateSection template) {
		return dpia.getDpiaResponseSections().stream()
				.filter(section -> section.getDpiaTemplateSection().getId() == template.getId())
				.findAny()
				.orElseGet(() -> {
					final DPIAResponseSection created = new DPIAResponseSection();
					created.setDpia(dpia);
					created.setDpiaTemplateSection(template);
					created.setSelected(true);
					final DPIAResponseSection saved = responseSectionService.save(created);
					dpia.getDpiaResponseSections().add(saved);
					return saved;
				});
	}

	private DPIAResponseSectionAnswer findOrCreateAnswer(final DPIAResponseSection responseSection, final DPIATemplateQuestion question) {
		return responseSection.getDpiaResponseSectionAnswers().stream()
				.filter(answer -> answer.getDpiaTemplateQuestion().getId() == question.getId())
				.findAny()
				.orElseGet(() -> {
					final DPIAResponseSectionAnswer created = new DPIAResponseSectionAnswer();
					created.setDpiaResponseSection(responseSection);
					created.setDpiaTemplateQuestion(question);
					final DPIAResponseSectionAnswer saved = responseAnswerService.save(created);
					responseSection.getDpiaResponseSectionAnswers().add(saved);
					return saved;
				});
	}

	private static DpiaSectionEO toEO(final DPIATemplateSection section, final DPIAResponseSection response) {
		final Map<Long, DPIAResponseSectionAnswer> answers = response == null
				? Map.of()
				: response.getDpiaResponseSectionAnswers().stream()
				.collect(Collectors.toMap(answer -> answer.getDpiaTemplateQuestion().getId(), Function.identity(), (first, second) -> first));
		final List<DpiaAnswerEO> answerEOs = section.getDpiaTemplateQuestions().stream()
				.filter(question -> !question.isDeleted())
				.sorted(Comparator.comparing(DPIATemplateQuestion::getSortKey, Comparator.nullsLast(Comparator.naturalOrder())))
				.map(question -> DpiaAnswerEO.builder()
						.questionId(question.getId())
						.question(question.getQuestion())
						.instructions(question.getInstructions())
						.response(answers.get(question.getId()) == null ? null : answers.get(question.getId()).getResponse())
						.build())
				.toList();
		return DpiaSectionEO.builder()
				.sectionId(section.getId())
				.heading(section.getHeading())
				.explainer(section.getExplainer())
				.canOptOut(section.isCanOptOut())
				.selected(response != null && response.isSelected())
				.answers(answerEOs)
				.build();
	}

	private DPIA findInternalDpia(final Long id) {
		final DPIA dpia = dpiaService.findOptional(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "DPIA not found"));
		if (dpia.isFromExternalSource()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "An external DPIA has no sections");
		}
		return dpia;
	}
}
