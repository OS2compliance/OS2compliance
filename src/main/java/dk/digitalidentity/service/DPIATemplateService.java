package dk.digitalidentity.service;

import dk.digitalidentity.exception.DpiaTemplateException;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Changes the sections and the questions of the DPIA template, the way the user interface and the API both do it.
 * <p>
 * The methods run in the transaction of the caller.
 */
@Service
@RequiredArgsConstructor
public class DPIATemplateService {
	private static final Comparator<DPIATemplateSection> SECTION_ORDER = Comparator.comparingLong(section -> keyOf(section.getSortKey()));
	private static final Comparator<DPIATemplateQuestion> QUESTION_ORDER = Comparator.comparingLong(question -> keyOf(question.getSortKey()));

	private final DPIATemplateSectionService sectionService;
	private final DPIATemplateQuestionService questionService;
	private final DPIAService dpiaService;

	/**
	 * Only sections that can be opted out of can be opted out of. Opting in again is always possible.
	 */
	public void setOptedOut(final DPIATemplateSection section, final boolean optedOut) {
		if (optedOut && !section.isCanOptOut()) {
			throw new DpiaTemplateException(DpiaTemplateException.Reason.CANNOT_OPT_OUT);
		}
		section.setHasOptedOut(optedOut);
		sectionService.save(section);
	}

	/**
	 * Swaps places with the section above it, or the one below it. Nothing happens at the ends.
	 */
	public void moveSection(final DPIATemplateSection section, final boolean down) {
		final List<DPIATemplateSection> ordered = sectionService.findAll().stream()
				.sorted(down ? SECTION_ORDER.reversed() : SECTION_ORDER)
				.toList();
		swapWithPrevious(ordered, section.getId(), DPIATemplateSection::getId, DPIATemplateSection::getSortKey,
				DPIATemplateSection::setSortKey, sectionService::save);
	}

	/**
	 * Swaps places with the question above it in the same section, or the one below it. Nothing happens at the ends.
	 */
	public void moveQuestion(final DPIATemplateQuestion question, final boolean down) {
		final List<DPIATemplateQuestion> ordered = question.getDpiaTemplateSection().getDpiaTemplateQuestions().stream()
				.filter(other -> !other.isDeleted())
				.sorted(down ? QUESTION_ORDER.reversed() : QUESTION_ORDER)
				.toList();
		swapWithPrevious(ordered, question.getId(), DPIATemplateQuestion::getId, DPIATemplateQuestion::getSortKey,
				DPIATemplateQuestion::setSortKey, questionService::save);
	}

	/**
	 * Creates a question last in the section. The instructions are cleaned to XHTML, which the PDF of a DPIA needs.
	 */
	public DPIATemplateQuestion createQuestion(final DPIATemplateSection section, final String question, final String instructions) throws IOException {
		final DPIATemplateQuestion created = new DPIATemplateQuestion();
		created.setQuestion(question);
		created.setInstructions(cleanInstructions(instructions));
		created.setDpiaTemplateSection(section);
		created.setSortKey(maxSortKey(section) + 1);
		// Saved on its own, so that this question gets its ID. Saving the section would save a copy of it instead
		questionService.save(created);
		section.getDpiaTemplateQuestions().add(created);
		return created;
	}

	/**
	 * Replaces the question and the instructions. A target section that is another section than the one the question is
	 * in moves the question last in it.
	 */
	public void updateQuestion(final DPIATemplateQuestion question, final String text, final String instructions, final DPIATemplateSection targetSection) throws IOException {
		question.setQuestion(text);
		question.setInstructions(cleanInstructions(instructions));
		if (targetSection != null && targetSection.getId() != question.getDpiaTemplateSection().getId()) {
			question.setSortKey(maxSortKey(targetSection) + 1);
			// Only the question refers to its section in the database. The lists of the two sections are left alone: a question
			// that is removed from a list is deleted (orphan removal), even when it is added to another list
			question.setDpiaTemplateSection(targetSection);
		}
		questionService.save(question);
	}

	/**
	 * The question is only marked as deleted, because DPIAs that have answered it still refer to it.
	 */
	public void deleteQuestion(final DPIATemplateQuestion question) {
		question.setDeleted(true);
		questionService.save(question);
	}

	private String cleanInstructions(final String instructions) throws IOException {
		return StringUtils.hasText(instructions) ? dpiaService.toXHTML(instructions) : null;
	}

	// The highest key including the deleted questions, so a new question never gets the key of an old one
	private static long maxSortKey(final DPIATemplateSection section) {
		return section.getDpiaTemplateQuestions().stream()
				.mapToLong(question -> keyOf(question.getSortKey()))
				.max()
				.orElse(0L);
	}

	private static long keyOf(final Long sortKey) {
		return sortKey == null ? 0L : sortKey;
	}

	private static <T> void swapWithPrevious(final List<T> ordered, final long targetId, final ToLongFunction<T> idOf,
			final Function<T, Long> keyOf, final BiConsumer<T, Long> setKey, final Consumer<T> save) {
		for (int index = 1; index < ordered.size(); index++) {
			final T current = ordered.get(index);
			if (idOf.applyAsLong(current) == targetId) {
				final T previous = ordered.get(index - 1);
				final Long newKey = keyOf.apply(previous);
				setKey.accept(previous, keyOf.apply(current));
				setKey.accept(current, newKey);
				save.accept(previous);
				save.accept(current);
				return;
			}
		}
	}
}
