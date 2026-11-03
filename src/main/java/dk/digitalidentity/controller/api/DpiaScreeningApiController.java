package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.ChoiceDPIADao;
import dk.digitalidentity.model.api.ChoiceValueEO;
import dk.digitalidentity.model.api.DpiaEO;
import dk.digitalidentity.model.api.DpiaScreeningAnswerEO;
import dk.digitalidentity.model.api.DpiaScreeningEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.ChoiceDPIA;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DataProtectionImpactAssessmentScreening;
import dk.digitalidentity.model.entity.DataProtectionImpactScreeningAnswer;
import dk.digitalidentity.service.DPIAService;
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

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = "/api/v1/dpias/{id}/screening")
@Tag(name = "DPIA screening resource")
@RequiredArgsConstructor
public class DpiaScreeningApiController {
	private final DPIAService dpiaService;
	private final ChoiceDPIADao choiceDPIADao;

	@Operation(summary = "Fetch the screening of a DPIA", description = "All screening questions with the answer the DPIA has given to each, and the conclusion. External DPIAs have no screening.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The screening"),
			@ApiResponse(responseCode = "404", description = "DPIA not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public DpiaScreeningEO read(@PathVariable final Long id) {
		final DataProtectionImpactAssessmentScreening screening = findInternalDpia(id).getDpiaScreening();
		final Map<Long, DataProtectionImpactScreeningAnswer> answers = screening == null
				? Map.of()
				: screening.getDpiaScreeningAnswers().stream()
				.collect(Collectors.toMap(answer -> answer.getChoice().getId(), Function.identity(), (first, second) -> first));
		final List<DpiaScreeningAnswerEO> answerEOs = choiceDPIADao.findAll().stream()
				.sorted(Comparator.comparing(ChoiceDPIA::getId))
				.map(choice -> toEO(choice, answers.get(choice.getId())))
				.toList();
		final DpiaEO.ScreeningConclusion conclusion = screening == null || screening.getConclusion() == null
				? DpiaEO.ScreeningConclusion.GREY
				: DpiaEO.ScreeningConclusion.valueOf(screening.getConclusion().name());
		return DpiaScreeningEO.builder().conclusion(conclusion).answers(answerEOs).build();
	}

	@Operation(summary = "Update the screening of a DPIA", description = "Replaces the answers, so answers that are left out or empty are removed. The conclusion is calculated from the answers, like in the user interface.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "DPIA not found, or the DPIA is external", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final DpiaScreeningEO dpiaScreeningEO) {
		final DPIA dpia = findInternalDpia(id);
		final Map<String, ChoiceDPIA> choices = choiceDPIADao.findAll().stream()
				.collect(Collectors.toMap(ChoiceDPIA::getIdentifier, Function.identity()));

		final Set<String> seen = new HashSet<>();
		final Map<String, String> answers = new HashMap<>();
		for (final DpiaScreeningAnswerEO answer : dpiaScreeningEO.getAnswers() == null ? List.<DpiaScreeningAnswerEO>of() : dpiaScreeningEO.getAnswers()) {
			final ChoiceDPIA choice = choices.get(answer.getChoiceIdentifier());
			if (choice == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown screening question " + answer.getChoiceIdentifier());
			}
			if (!seen.add(answer.getChoiceIdentifier())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Screening question " + answer.getChoiceIdentifier() + " is answered more than once");
			}
			if (!StringUtils.hasText(answer.getAnswer())) {
				continue;
			}
			if (choice.getValues().stream().noneMatch(value -> value.getIdentifier().equals(answer.getAnswer()))) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'" + answer.getAnswer() + "' is not a possible answer to " + answer.getChoiceIdentifier());
			}
			answers.put(answer.getChoiceIdentifier(), answer.getAnswer());
		}

		final DataProtectionImpactAssessmentScreening screening = findOrCreateScreening(dpia);
		screening.getDpiaScreeningAnswers().removeIf(existing -> !answers.containsKey(existing.getChoice().getIdentifier()));
		answers.forEach((choiceIdentifier, answer) -> screening.getDpiaScreeningAnswers().stream()
				.filter(existing -> existing.getChoice().getIdentifier().equals(choiceIdentifier))
				.findAny()
				.ifPresentOrElse(
						existing -> existing.setAnswer(answer),
						() -> screening.getDpiaScreeningAnswers().add(DataProtectionImpactScreeningAnswer.builder()
								.assessment(screening)
								.choice(choices.get(choiceIdentifier))
								.answer(answer)
								.build())));
		screening.setConclusion(dpiaService.calculateScreeningConclusion(screening.getDpiaScreeningAnswers()));
	}

	// Older DPIAs can be missing their screening, the user interface creates it when they are opened
	private DataProtectionImpactAssessmentScreening findOrCreateScreening(final DPIA dpia) {
		if (dpia.getDpiaScreening() == null) {
			final DataProtectionImpactAssessmentScreening created = new DataProtectionImpactAssessmentScreening();
			created.setDpia(dpia);
			dpia.setDpiaScreening(created);
		}
		return dpia.getDpiaScreening();
	}

	private static DpiaScreeningAnswerEO toEO(final ChoiceDPIA choice, final DataProtectionImpactScreeningAnswer answer) {
		final List<ChoiceValueEO> possibleAnswers = choice.getValues().stream()
				.sorted(Comparator.comparing(value -> value.getIdentifier()))
				.map(value -> ChoiceValueEO.builder().identifier(value.getIdentifier()).name(value.getCaption()).build())
				.toList();
		return DpiaScreeningAnswerEO.builder()
				.choiceIdentifier(choice.getIdentifier())
				.question(choice.getName())
				.category(choice.getCategory())
				.possibleAnswers(possibleAnswers)
				.answer(answer == null ? null : answer.getAnswer())
				.build();
	}

	private DPIA findInternalDpia(final Long id) {
		final DPIA dpia = dpiaService.findOptional(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "DPIA not found"));
		if (dpia.isFromExternalSource()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "An external DPIA has no screening");
		}
		return dpia;
	}
}
