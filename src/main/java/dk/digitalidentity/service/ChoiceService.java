package dk.digitalidentity.service;

import dk.digitalidentity.dao.ChoiceListDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.exception.ChoiceValueException;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static dk.digitalidentity.util.ComplianceStringUtils.asNumber;

@Service
public class ChoiceService {
	// valp7 er artikel 9 og valp8 databeskyttelseslovens §8, så artikel 10 skal ind imellem dem
	public static final Comparator<ChoiceValue> GDPR_ORDER = Comparator.comparingDouble(
			c -> "register-gdpr-art10".equals(c.getIdentifier()) ? 7.5 : asNumber(c.getIdentifier()));

    private final ChoiceValueDao choiceValueDao;
    private final ChoiceListDao choiceListDao;

    public Optional<ChoiceList> findChoiceList(long id) {
        return choiceListDao.findById(id);
    }

	public List<ChoiceValue> findAllByIds(Collection<Long> ids) {
		return choiceValueDao.findAllById(ids);
	}

    public ChoiceService(final ChoiceValueDao choiceValueDao, final ChoiceListDao choiceListDao) {
        this.choiceValueDao = choiceValueDao;
        this.choiceListDao = choiceListDao;
    }

	public Set<ChoiceValue> findChoiceValuesForListIdentifier(String listIdentifier) {
		return choiceValueDao.findByLists_Identifier(listIdentifier);
	}

    public List<ChoiceValue> getValues(final Set<String> identifiers) {
        return choiceValueDao.findByIdentifierIn(identifiers);
    }

    public Optional<ChoiceValue> getValue(final String identifier) {
        return choiceValueDao.findByIdentifier(identifier);
    }

    public String getCaption(final String identifier, final String defaultValue) {
        return choiceValueDao.findByIdentifier(identifier).map(ChoiceValue::getCaption).orElse(defaultValue);
    }

    public Optional<ChoiceList> findChoiceList(final String identifier) {
        return choiceListDao.findByIdentifier(identifier);
    }

	public List<ChoiceValue> getChoicesOrderedByIdentifier(final ChoiceList choiceList) {
		return choiceList.getValues().stream()
				.sorted(Comparator.comparing(ChoiceValue::getIdentifier))
				.toList();
	}

    public List<ChoiceList> getAllCustomizableChoiceLists() {
        return choiceListDao.findByCustomizableTrue();
    }

    public ChoiceList save(ChoiceList choiceList) {
        return choiceListDao.save(choiceList);
    }

    public ChoiceValue save(ChoiceValue choiceValue) {
        return choiceValueDao.save(choiceValue);
    }

    public ChoiceValue update(long id, String caption) {
        ChoiceValue foundValue = choiceValueDao.findById(id)
            .orElseThrow();
        boolean changed = false;
        if (!Objects.equals(caption, foundValue.getCaption())) {
            foundValue.setCaption(caption);
            changed = true;
        }

        if (changed) {
            return choiceValueDao.save(foundValue);
        }
        return foundValue;
    }

    public void delete (long id) {
        choiceValueDao.deleteById(id);
    }

    public ChoiceList getAssetTypeChoiceList(){
        return choiceListDao.findByIdentifier("asset-type")
            .orElseThrow();
    }

	public ChoiceList getAssetCategoryChoiceList() {
		return choiceListDao.findByIdentifier("asset-category")
				.orElseThrow();
	}

	// Ordered by id, so the values keep the order they were created in
	public List<ChoiceValue> getAssetCategories() {
		return getAssetCategoryChoiceList().getValues().stream()
				.sorted(Comparator.comparing(ChoiceValue::getId))
				.toList();
	}

	public ChoiceList saveChoiceList(ChoiceList choiceList) {
		return choiceListDao.save(choiceList);
	}

	public Optional<ChoiceValue> findById(long id) {
		return choiceValueDao.findById(id);
	}

	public List<ChoiceList> findByIds(List<Long> ids) {
		return choiceListDao.findAllById(ids);
	}

	/**
	 * A value of the choice list, so a value of another list cannot be changed through this one.
	 */
	public Optional<ChoiceValue> findValueInList(final ChoiceList list, final Long valueId) {
		return list.getValues().stream()
				.filter(value -> value.getId().equals(valueId))
				.findAny();
	}

	/**
	 * Creates a value that can be changed and deleted, like every value users make. Only lists that can be customized can
	 * get new values.
	 */
	@Transactional
	public ChoiceValue createValue(final ChoiceList list, final String identifier, final String caption, final String description) {
		requireCustomizable(list);
		if (choiceValueDao.existsByIdentifier(identifier)) {
			throw new ChoiceValueException(ChoiceValueException.Reason.DUPLICATE_IDENTIFIER, identifier);
		}
		final ChoiceValue value = choiceValueDao.save(ChoiceValue.builder()
				.identifier(identifier)
				.caption(caption)
				.description(description)
				.editable(true)
				.build());
		list.getValues().add(value);
		choiceListDao.save(list);
		return value;
	}

	/**
	 * Every value of a list that can be customized can be renamed, also the ones that come with OS2compliance, which is what
	 * the admin page allows. Only values users have made can be deleted.
	 */
	@Transactional
	public void updateValue(final ChoiceList list, final ChoiceValue value, final String caption, final String description) {
		requireCustomizable(list);
		value.setCaption(caption);
		value.setDescription(description);
		choiceValueDao.save(value);
	}

	/**
	 * Only values that were made by users can be deleted, and only when nothing refers to them.
	 */
	@Transactional
	public void deleteValue(final ChoiceList list, final ChoiceValue value) {
		requireCustomizable(list);
		requireEditable(value);
		list.getValues().remove(value);
		choiceListDao.save(list);
		choiceValueDao.delete(value);
		try {
			// The database refuses the delete if something points at the value, so it is flushed here to be able to tell
			choiceValueDao.flush();
		} catch (final DataIntegrityViolationException e) {
			throw new ChoiceValueException(ChoiceValueException.Reason.IN_USE, value.getIdentifier());
		}
	}

	public static void requireCustomizable(final ChoiceList list) {
		if (!list.isCustomizable()) {
			throw new ChoiceValueException(ChoiceValueException.Reason.LIST_NOT_CUSTOMIZABLE, list.getIdentifier());
		}
	}

	private static void requireEditable(final ChoiceValue value) {
		if (!value.isEditable()) {
			throw new ChoiceValueException(ChoiceValueException.Reason.VALUE_NOT_EDITABLE, value.getIdentifier());
		}
	}
}
