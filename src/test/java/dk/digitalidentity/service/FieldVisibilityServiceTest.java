package dk.digitalidentity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;

class FieldVisibilityServiceTest {
	private static final String KEY = FieldModule.ASSET.settingKey();

	private SettingsService settingsService;
	private FieldVisibilityService service;

	@BeforeEach
	void setUp() {
		settingsService = mock(SettingsService.class);
		service = new FieldVisibilityService(settingsService);
	}

	private void stored(final String value) {
		when(settingsService.getString(eq(KEY), anyString())).thenReturn(value);
	}

	@Test
	void nothingIsHiddenWhenNothingIsStored() {
		stored("");

		assertThat(service.getHiddenKeys(FieldModule.ASSET)).isEmpty();
		assertThat(service.shown("ASSET", "contractDate")).isTrue();
	}

	@Test
	void storedKeysAreHidden() {
		stored("contractDate, description");

		assertThat(service.shown("ASSET", "contractDate")).isFalse();
		assertThat(service.shown("ASSET", "description")).isFalse();
		assertThat(service.shown("ASSET", "archive")).isTrue();
		assertThat(service.hiddenClass("ASSET", "contractDate")).isEqualTo("d-none");
		assertThat(service.hiddenClass("ASSET", "archive")).isEmpty();
	}

	@Test
	void lockedAndUnknownStoredKeysAreIgnored() {
		stored("criticality,removedField,archive");

		assertThat(service.getHiddenKeys(FieldModule.ASSET)).containsExactly("archive");
	}

	@Test
	void noModuleHidesNothing() {
		// a fragment shared with a module that is not configurable yet
		assertThat(service.hiddenClass(null, "accessWhoIdentifiers")).isEmpty();
		verifyNoInteractions(settingsService);
	}

	@Test
	void unknownKeyInTemplateFails() {
		stored("");

		assertThatThrownBy(() -> service.shown("ASSET", "contractDat")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void gridAndExcelNamesFollowTheMapping() {
		stored("operationResponsibleUsers,emergencyPlanLink");

		assertThat(service.getHiddenGridColumnIds(FieldModule.ASSET)).containsExactly("operationResponsible");
		assertThat(service.getHiddenExcelFields(FieldModule.ASSET)).containsExactly("operationResponsibleUsers");
	}

	@Test
	void excelFieldsAreFoundFromTheExportDto() {
		stored("description");

		assertThat(service.getHiddenExcelFields(AssetDTO.class)).containsExactly("description");
		assertThat(service.getHiddenExcelFields(String.class)).isEmpty();
		assertThat(service.getHiddenGridColumnIds("ASSET")).containsExactly("description");
	}

	@Test
	void lockedFieldCannotBeHidden() {
		assertThatThrownBy(() -> service.setHiddenKeys(FieldModule.ASSET, List.of("archive", "criticality")))
				.isInstanceOf(IllegalArgumentException.class);
		verifyNoInteractions(settingsService);
	}

	@Test
	void emptySelectionIsStoredSoAllFieldsAreShownAgain() {
		service.setHiddenKeys(FieldModule.ASSET, List.of());

		verify(settingsService).setString(KEY, "");
	}

	@Test
	void uncheckedUnlockedFieldsBecomeHidden() {
		final var allUnlockedExceptTwo = FieldModule.ASSET.fields().stream()
				.filter(f -> !f.isLocked())
				.map(f -> f.getKey())
				.filter(k -> !k.equals("archive") && !k.equals("emergencyPlanLink"))
				.toList();

		service.setShownKeys(FieldModule.ASSET, allUnlockedExceptTwo);

		// stored in enum order
		verify(settingsService).setString(KEY, "emergencyPlanLink,archive");
	}

	@Test
	void allCheckedHidesNothing() {
		final var allUnlocked = FieldModule.ASSET.fields().stream().filter(f -> !f.isLocked()).map(f -> f.getKey()).toList();

		service.setShownKeys(FieldModule.ASSET, allUnlocked);

		verify(settingsService).setString(KEY, "");
	}

	@Test
	void unknownShownKeyIsRejected() {
		assertThatThrownBy(() -> service.setShownKeys(FieldModule.ASSET, Set.of("nope")))
				.isInstanceOf(IllegalArgumentException.class);
		verifyNoInteractions(settingsService);
	}

	@Test
	void savingDropsTheCachedValue() {
		stored("archive");
		assertThat(service.shown("ASSET", "archive")).isFalse();

		service.setHiddenKeys(FieldModule.ASSET, List.of());
		stored("");

		assertThat(service.shown("ASSET", "archive")).isTrue();
		verify(settingsService, times(2)).getString(eq(KEY), anyString());
	}
}
