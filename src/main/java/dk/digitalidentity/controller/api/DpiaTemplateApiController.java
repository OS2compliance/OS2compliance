package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.DpiaTemplateOptOutEO;
import dk.digitalidentity.model.api.DpiaTemplateQuestionEO;
import dk.digitalidentity.model.api.DpiaTemplateQuestionWriteEO;
import dk.digitalidentity.model.api.DpiaTemplateSectionEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import dk.digitalidentity.service.DPIATemplateQuestionService;
import dk.digitalidentity.service.DPIATemplateSectionService;
import dk.digitalidentity.service.DPIATemplateService;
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

import java.io.IOException;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/dpia-template")
@Tag(name = "DPIA template resource")
@RequiredArgsConstructor
public class DpiaTemplateApiController {
	private static final Comparator<DPIATemplateSection> SECTION_ORDER = Comparator.comparingLong(section -> keyOf(section.getSortKey()));
	private static final Comparator<DPIATemplateQuestion> QUESTION_ORDER = Comparator.comparingLong(question -> keyOf(question.getSortKey()));

	private final DPIATemplateSectionService sectionService;
	private final DPIATemplateQuestionService questionService;
	private final DPIATemplateService dpiaTemplateService;

	@Operation(summary = "Fetch the DPIA template", description = "The sections of the template ordered like a DPIA, each with the questions that have not been deleted. Every DPIA gets its sections from the template.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The sections of the template"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "sections", produces = "application/json")
	public List<DpiaTemplateSectionEO> listSections() {
		return sectionService.findAll().stream().sorted(SECTION_ORDER).map(DpiaTemplateApiController::toEO).toList();
	}

	@Operation(summary = "Opt out of a section, or opt in again", description = "The only thing that can be changed about a section is whether the organisation has opted out of it. Only sections that can be opted out of can be set to true.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the section cannot be opted out of", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "sections/{sectionId}/opt-out", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void optOut(@PathVariable final Long sectionId, @Valid @RequestBody final DpiaTemplateOptOutEO optOutEO) {
		dpiaTemplateService.setOptedOut(findSection(sectionId), optOutEO.getHasOptedOut());
	}

	@Operation(summary = "Move a section up", description = "Swaps places with the section above it. Nothing happens if it is already first.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "sections/{sectionId}/move-up")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveSectionUp(@PathVariable final Long sectionId) {
		dpiaTemplateService.moveSection(findSection(sectionId), false);
	}

	@Operation(summary = "Move a section down", description = "Swaps places with the section below it. Nothing happens if it is already last.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "sections/{sectionId}/move-down")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveSectionDown(@PathVariable final Long sectionId) {
		dpiaTemplateService.moveSection(findSection(sectionId), true);
	}

	@Operation(summary = "Create a question in a section", description = "The question is placed last in the section. Existing DPIAs get it too. Questions have no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created question"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Section not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "sections/{sectionId}/questions", produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public DpiaTemplateQuestionEO createQuestion(@PathVariable final Long sectionId, @Valid @RequestBody final DpiaTemplateQuestionWriteEO questionEO) throws IOException {
		return toEO(dpiaTemplateService.createQuestion(findSection(sectionId), questionEO.getQuestion(), questionEO.getInstructions()));
	}

	@Operation(summary = "Update a question", description = "Replaces the question and the instructions, so instructions that are left out are cleared. A sectionId moves the question to the end of another section. The text a new answer starts with cannot be changed.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request, or the section to move to does not exist", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "questions/{questionId}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void updateQuestion(@PathVariable final Long questionId, @Valid @RequestBody final DpiaTemplateQuestionWriteEO questionEO) throws IOException {
		final DPIATemplateQuestion question = findQuestion(questionId);
		final DPIATemplateSection targetSection = questionEO.getSectionId() == null ? null : sectionService.findById(questionEO.getSectionId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The section to move the question to does not exist"));
		dpiaTemplateService.updateQuestion(question, questionEO.getQuestion(), questionEO.getInstructions(), targetSection);
	}

	@Operation(summary = "Delete a question", description = "The question is only marked as deleted, because DPIAs that have answered it still refer to it. It is no longer shown in the template or in new DPIAs.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "questions/{questionId}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteQuestion(@PathVariable final Long questionId) {
		dpiaTemplateService.deleteQuestion(findQuestion(questionId));
	}

	@Operation(summary = "Move a question up", description = "Swaps places with the question above it in the same section. Nothing happens if it is already first.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "questions/{questionId}/move-up")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveQuestionUp(@PathVariable final Long questionId) {
		dpiaTemplateService.moveQuestion(findQuestion(questionId), false);
	}

	@Operation(summary = "Move a question down", description = "Swaps places with the question below it in the same section. Nothing happens if it is already last.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "404", description = "Question not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(value = "questions/{questionId}/move-down")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void moveQuestionDown(@PathVariable final Long questionId) {
		dpiaTemplateService.moveQuestion(findQuestion(questionId), true);
	}

	private DPIATemplateSection findSection(final Long sectionId) {
		return sectionService.findById(sectionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
	}

	private DPIATemplateQuestion findQuestion(final Long questionId) {
		return questionService.findById(questionId)
				.filter(question -> !question.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
	}

	private static long keyOf(final Long sortKey) {
		return sortKey == null ? 0L : sortKey;
	}

	private static DpiaTemplateSectionEO toEO(final DPIATemplateSection section) {
		return DpiaTemplateSectionEO.builder()
				.id(section.getId())
				.sortKey(section.getSortKey())
				.identifier(section.getIdentifier())
				.heading(section.getHeading())
				.explainer(section.getExplainer())
				.canOptOut(section.isCanOptOut())
				.hasOptedOut(section.isHasOptedOut())
				.questions(section.getDpiaTemplateQuestions().stream()
						.filter(question -> !question.isDeleted())
						.sorted(QUESTION_ORDER)
						.map(DpiaTemplateApiController::toEO)
						.toList())
				.build();
	}

	private static DpiaTemplateQuestionEO toEO(final DPIATemplateQuestion question) {
		return DpiaTemplateQuestionEO.builder()
				.id(question.getId())
				.sortKey(question.getSortKey())
				.question(question.getQuestion())
				.instructions(question.getInstructions())
				.answerTemplate(question.getAnswerTemplate())
				.build();
	}
}
