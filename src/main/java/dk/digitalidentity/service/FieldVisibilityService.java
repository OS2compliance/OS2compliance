package dk.digitalidentity.service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.RequiredArgsConstructor;

/**
 * Installation-wide field visibility per module (COMPLY-419/427).
 * <p>
 * The hidden field keys of a module are stored as one comma separated setting, {@link FieldModule#settingKey()}.
 * Hiding a field never touches its data. Locked fields can never be hidden: they are rejected on save and
 * filtered away on read, so a field that becomes locked later is shown again automatically.
 */
@Service
@RequiredArgsConstructor
public class FieldVisibilityService {
	private static final String SEPARATOR = ",";
	private static final long CACHE_TTL_NANOS = Duration.ofMinutes(1).toNanos();

	private final SettingsService settingsService;

	// Detail pages ask once per field; the cache expires because a save on another instance never drops it here.
	private final Map<FieldModule, CachedKeys> hiddenKeysCache = new ConcurrentHashMap<>();

	private record CachedKeys(Set<String> keys, long loadedAt) {}

	public Set<String> getHiddenKeys(final FieldModule module) {
		// compute, not get and put: the remove on save then waits for a load in progress instead of being overwritten by it
		return hiddenKeysCache.compute(module, (m, cached) -> cached != null && System.nanoTime() - cached.loadedAt() < CACHE_TTL_NANOS
				? cached
				: new CachedKeys(loadHiddenKeys(m), System.nanoTime())).keys();
	}

	/** For the settings form, which posts every module back, so a cached value from before a save elsewhere would be saved again. */
	public Set<String> getStoredHiddenKeys(final FieldModule module) {
		return loadHiddenKeys(module);
	}

	/** Throws IllegalArgumentException for a key the module does not know, so a typo in a template fails loudly. */
	public boolean isHidden(final FieldModule module, final String key) {
		return getHiddenKeys(module).contains(module.field(key).getKey());
	}

	/** For Thymeleaf: {@code th:if="${@fieldVisibilityService.shown('ASSET', 'contractDate')}"}. */
	public boolean shown(final String module, final String key) {
		return !isHidden(FieldModule.valueOf(module), key);
	}

	/**
	 * For Thymeleaf: {@code th:classappend="${@fieldVisibilityService.hiddenClass('ASSET', 'contractDate')}"}.
	 * Hidden fields are rendered with d-none rather than left out, so the form still posts their stored value
	 * and saving never clears them, and scripts that look the inputs up by id keep working.
	 * <p>
	 * A null module never hides anything, for fragments shared with a module that is not configurable yet.
	 */
	public String hiddenClass(final String module, final String key) {
		return module == null || shown(module, key) ? "" : "d-none";
	}

	/** Column ids the column picker must never show. */
	public Set<String> getHiddenGridColumnIds(final FieldModule module) {
		return hiddenFieldValues(module, ConfigurableField::getGridColumnId);
	}

	/** For Thymeleaf, handed to ColumnOptions as never shown: {@code [[${@fieldVisibilityService.getHiddenGridColumnIds('ASSET')}]]}. */
	public Set<String> getHiddenGridColumnIds(final String module) {
		return getHiddenGridColumnIds(FieldModule.valueOf(module));
	}

	/** Export DTO field names that must be left out of the Excel export and its column list. */
	public Set<String> getHiddenExcelFields(final FieldModule module) {
		return hiddenFieldValues(module, ConfigurableField::getExcelField);
	}

	/**
	 * Hidden Excel fields for an export DTO, so the export can filter on the DTO class alone and every module
	 * registered in FieldModule is covered without touching its controller. Empty for DTOs of no module.
	 */
	public Set<String> getHiddenExcelFields(final Class<?> exportDto) {
		return Arrays.stream(FieldModule.values())
				.filter(m -> exportDto.equals(m.getExportDto()))
				.flatMap(m -> getHiddenExcelFields(m).stream())
				.collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * Replaces the hidden fields of the module. An empty collection shows every field again.
	 * Unknown and locked keys are rejected, the UI never offers them.
	 */
	public void setHiddenKeys(final FieldModule module, final Collection<String> keys) {
		final Set<String> validated = new LinkedHashSet<>();
		for (final String key : keys) {
			final ConfigurableField field = module.field(key);
			if (field.isLocked()) {
				throw new IllegalArgumentException("Feltet " + module.name() + "." + key + " er låst og kan ikke fravælges");
			}
			validated.add(field.getKey());
		}

		// Saved through setString and not the settings form, which drops settings with an empty value
		// and would then never store "all fields shown".
		settingsService.setString(module.settingKey(), String.join(SEPARATOR, validated));
		hiddenKeysCache.remove(module);

		// Drop it again when the transaction ends: a read before the commit may have cached the old value,
		// and after a rollback the cache may hold a value that was never stored.
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(final int status) {
					hiddenKeysCache.remove(module);
				}
			});
		}
	}

	/**
	 * Saves the field visibility from the settings form, where a checked box means the field is shown.
	 * Every key of the module that is not locked and not shown becomes hidden.
	 */
	public void setShownKeys(final FieldModule module, final Collection<String> shownKeys) {
		shownKeys.forEach(module::field); // reject unknown keys
		setHiddenKeys(module, module.fields().stream()
				.filter(f -> !f.isLocked())
				.map(ConfigurableField::getKey)
				.filter(key -> !shownKeys.contains(key))
				.toList());
	}

	private Set<String> hiddenFieldValues(final FieldModule module, final Function<ConfigurableField, String> value) {
		final Set<String> hiddenKeys = getHiddenKeys(module);
		return module.fields().stream()
				.filter(f -> hiddenKeys.contains(f.getKey()))
				.map(value)
				.filter(Objects::nonNull)
				.collect(Collectors.toUnmodifiableSet());
	}

	private Set<String> loadHiddenKeys(final FieldModule module) {
		final Set<String> stored = Arrays.stream(settingsService.getString(module.settingKey(), "").split(SEPARATOR))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.collect(Collectors.toSet());

		// Keys of removed fields are ignored, and locked fields are never hidden.
		return module.fields().stream()
				.filter(f -> !f.isLocked())
				.map(ConfigurableField::getKey)
				.filter(stored::contains)
				.collect(Collectors.toUnmodifiableSet());
	}
}
