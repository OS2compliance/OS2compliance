package dk.digitalidentity.service;

import dk.digitalidentity.dao.StandardSectionDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.exception.StandardStructureException;
import dk.digitalidentity.exception.StandardStructureException.Reason;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.StandardTemplate;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.enums.StandardSectionStatus;
import dk.digitalidentity.util.StandardSectionNumbering;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Changes the groups and the sections of a standard that the organisation has made, the way the user interface and the API
 * both do it. The numbers of the sections are kept in order, and the name of a section follows its number.
 * <p>
 * The methods are not transactional on their own. They run in the transaction of the caller, so a caller that catches a
 * {@link StandardStructureException} can still answer the user without the transaction being marked for rollback.
 */
@Service
@RequiredArgsConstructor
public class StandardStructureService {
	private static final int MAX_NUMBER_DIGITS = 9;
	// Identifiers can only clash a few times (a counter that stopped), so hitting the limit means the data is corrupt
	private static final int MAX_IDENTIFIER_ATTEMPTS = 100;
	private static final Pattern TRAILING_NUMBER = Pattern.compile("(\\d+)$");

	private static final int MAX_NAME_LENGTH = 150;

	private final StandardTemplateSectionDao standardTemplateSectionDao;
	private final StandardSectionDao standardSectionDao;
	private final StandardSectionService standardSectionService;
	private final RelationService relationService;

	public StandardTemplateSection createGroup(final StandardTemplate template, final String number, final String text) {
		final String trimmed = number.trim();
		final int sortKey = sortKeyOfGroupNumber(trimmed);
		requireUniqueGroupNumber(template, trimmed, null);
		final String identifier = template.getIdentifier().toLowerCase() + "_" + trimmed;
		// Saving a group with an identifier that exists would overwrite that group
		if (standardTemplateSectionDao.existsById(identifier)) {
			throw new StandardStructureException(Reason.IDENTIFIER_TAKEN, identifier);
		}
		final StandardTemplateSection group = standardTemplateSectionDao.save(StandardTemplateSection.builder()
				.identifier(identifier)
				.section(trimmed)
				.description(text)
				.sortKey(sortKey)
				.standardTemplate(template)
				.build());
		if (template.getStandardTemplateSections() == null) {
			template.setStandardTemplateSections(new ArrayList<>());
		}
		template.getStandardTemplateSections().add(group);
		return group;
	}

	/**
	 * A new number of the group gives its sections new numbers that start with it, and their names follow.
	 */
	public void updateGroup(final StandardTemplate template, final StandardTemplateSection group, final String number, final String text) {
		final String trimmed = number.trim();
		if (!trimmed.equals(group.getSection().trim())) {
			final int sortKey = sortKeyOfGroupNumber(trimmed);
			requireUniqueGroupNumber(template, trimmed, group);
			group.setSection(trimmed);
			group.setSortKey(sortKey);
			for (final StandardTemplateSection child : group.getChildren()) {
				// A section keeps its own number, which is the last segment
				final String[] segments = child.getSection().trim().split("\\.");
				final String newNumber = trimmed + "." + segments[segments.length - 1];
				applyNumber(child, newNumber, StandardSectionNumbering.sortKeyOf(trimmed, StandardSectionNumbering.trailingNumberOf(newNumber)));
			}
			standardTemplateSectionDao.saveAll(group.getChildren());
		}
		group.setDescription(text);
		standardTemplateSectionDao.save(group);
	}

	/**
	 * Deletes the group with its sections, their answers and their relations.
	 */
	public void deleteGroup(final StandardTemplateSection group) {
		group.getChildren().forEach(this::deleteInstance);
		deleteInstance(group);
		final StandardTemplate template = group.getStandardTemplate();
		if (template != null && template.getStandardTemplateSections() != null) {
			template.getStandardTemplateSections().remove(group);
		}
		standardTemplateSectionDao.delete(group);
	}

	/**
	 * Creates a section last in the group. It is selected and in progress, which is how a new section starts.
	 */
	public StandardTemplateSection createSection(final StandardTemplateSection group, final String text) {
		final Set<StandardTemplateSection> existingChildren = group.getChildren();

		// The number shown to users and the identifier are counted separately, so they cannot clash with other standards
		final String displaySection = StandardSectionNumbering.nextFreeDisplaySection(group.getSection(), existingChildren);
		String identifier = nextIdentifier(group.getIdentifier(), existingChildren);
		int attempts = 0;
		while (standardTemplateSectionDao.existsById(identifier)) {
			if (++attempts > MAX_IDENTIFIER_ATTEMPTS) {
				throw new StandardStructureException(Reason.NO_FREE_IDENTIFIER, group.getIdentifier());
			}
			// Saving would overwrite the section that has the identifier
			identifier = bumpTrailingNumber(identifier);
		}

		final StandardTemplateSection templateSection = StandardTemplateSection.builder()
				.identifier(identifier)
				.section(displaySection)
				.description(text)
				.parent(group)
				.sortKey(StandardSectionNumbering.sortKeyOf(group.getSection(), StandardSectionNumbering.trailingNumberOf(displaySection)))
				.build();
		final StandardTemplateSection saved;
		try {
			// Flushing here catches a section that is created at the same time, instead of failing when the transaction commits
			saved = standardTemplateSectionDao.saveAndFlush(templateSection);
		} catch (final DataIntegrityViolationException e) {
			// The statement failed, so the transaction cannot be committed
			TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
			throw new StandardStructureException(Reason.CONCURRENT_CREATION, identifier);
		}

		final StandardSection section = new StandardSection();
		section.setName(nameOf(displaySection, text));
		section.setTemplateSection(saved);
		section.setSelected(true);
		section.setStatus(StandardSectionStatus.IN_PROGRESS);
		saved.setStandardSection(standardSectionService.save(section));
		group.getChildren().add(saved);
		return saved;
	}

	/**
	 * Deletes the section with its answer and its relations, and gives the sections after it new numbers.
	 */
	public void deleteSection(final StandardTemplateSection section) {
		final StandardTemplateSection group = section.getParent();
		deleteInstance(section);
		if (group != null) {
			group.getChildren().remove(section);
		}
		standardTemplateSectionDao.delete(section);
		if (group != null) {
			renumberInOrder(group, group.getChildren().stream().sorted(Comparator.comparingInt(StandardTemplateSection::getSortKey)).toList());
		}
	}

	/**
	 * Gives the sections of the group the numbers 1, 2, 3 in the order of the list. The list has to be every section of the
	 * group exactly once, since numbering only some of them would leave duplicates.
	 */
	public void reorderSections(final StandardTemplateSection group, final List<String> identifiers) {
		final Map<String, StandardTemplateSection> byIdentifier = group.getChildren().stream()
				.collect(Collectors.toMap(StandardTemplateSection::getIdentifier, Function.identity()));
		if (identifiers == null || identifiers.isEmpty() || identifiers.size() != byIdentifier.size()
				|| !new HashSet<>(identifiers).equals(byIdentifier.keySet())) {
			throw new StandardStructureException(Reason.INVALID_ORDER, group.getIdentifier());
		}
		renumberInOrder(group, identifiers.stream().map(byIdentifier::get).toList());
	}

	/**
	 * Changes the text of a section. Its name is the number and the text, and the name is what the search, the relations,
	 * the tasks and the reports show, so it follows the text.
	 */
	public void changeText(final StandardTemplateSection section, final String text) {
		section.setDescription(text);
		final StandardSection instance = section.getStandardSection();
		if (instance != null) {
			instance.setName(nameOf(section.getSection(), text));
		}
	}

	private void requireUniqueGroupNumber(final StandardTemplate template, final String number, final StandardTemplateSection ownGroup) {
		if (template.getStandardTemplateSections() != null && template.getStandardTemplateSections().stream()
				.filter(group -> ownGroup == null || !group.getIdentifier().equals(ownGroup.getIdentifier()))
				.anyMatch(group -> number.equals(group.getSection().trim()))) {
			throw new StandardStructureException(Reason.DUPLICATE_NUMBER, number);
		}
	}

	// The sort key is the digits of the number, so it needs at least one and has to fit in an integer
	private static int sortKeyOfGroupNumber(final String number) {
		final String digits = number.replaceAll("[^0-9]", "");
		if (digits.isEmpty() || digits.length() > MAX_NUMBER_DIGITS) {
			throw new StandardStructureException(Reason.INVALID_NUMBER, number);
		}
		return Integer.parseInt(digits);
	}

	private void renumberInOrder(final StandardTemplateSection group, final List<StandardTemplateSection> ordered) {
		int position = 1;
		for (final StandardTemplateSection sibling : ordered) {
			applyNumber(sibling, group.getSection() + "." + position, StandardSectionNumbering.sortKeyOf(group.getSection(), position));
			position++;
		}
		standardTemplateSectionDao.saveAll(ordered);
	}

	// A section without an answer is numbered too, or it would keep its old number and clash with a new one
	private void applyNumber(final StandardTemplateSection section, final String number, final int sortKey) {
		section.setSection(number);
		section.setSortKey(sortKey);
		final StandardSection instance = section.getStandardSection();
		if (instance != null) {
			final String title = instance.getName() == null ? "" : instance.getName().replaceFirst("^\\S+\\s*", "");
			instance.setName(title.isEmpty() ? number : nameOf(number, title));
			standardSectionDao.save(instance);
		}
	}

	private void deleteInstance(final StandardTemplateSection templateSection) {
		standardSectionDao.findByTemplateSectionIdentifier(templateSection.getIdentifier()).ifPresent(instance -> {
			relationService.deleteRelatedTo(instance.getId());
			standardSectionDao.delete(instance);
		});
	}

	// The importer cuts the name at 150 characters, so a name that is built from a long text has to be cut too
	private static String nameOf(final String number, final String title) {
		return StringUtils.truncate(number + " " + title, MAX_NAME_LENGTH);
	}

	private static String nextIdentifier(final String parentIdentifier, final Set<StandardTemplateSection> siblings) {
		int max = 0;
		for (final StandardTemplateSection sibling : siblings) {
			final Matcher matcher = TRAILING_NUMBER.matcher(sibling.getIdentifier());
			if (matcher.find()) {
				max = Math.max(max, Integer.parseInt(matcher.group(1)));
			}
		}
		return parentIdentifier + "." + (max + 1);
	}

	private static String bumpTrailingNumber(final String identifier) {
		final Matcher matcher = TRAILING_NUMBER.matcher(identifier);
		if (!matcher.find()) {
			throw new StandardStructureException(Reason.NO_FREE_IDENTIFIER, identifier);
		}
		return identifier.substring(0, matcher.start()) + (Integer.parseInt(matcher.group(1)) + 1);
	}
}
