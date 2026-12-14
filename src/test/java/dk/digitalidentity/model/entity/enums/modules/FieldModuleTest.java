package dk.digitalidentity.model.entity.enums.modules;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dk.digitalidentity.model.ExcelColumn;
import dk.digitalidentity.model.entity.interfaces.ConfigurableField;

/**
 * Guards the hand written mapping in the module enums. Grid column ids live in JS and cannot be checked here.
 */
class FieldModuleTest {

	@ParameterizedTest
	@EnumSource(FieldModule.class)
	void keysAreUniqueAndStorable(final FieldModule module) {
		final var keys = module.fields().stream().map(ConfigurableField::getKey).toList();

		assertThat(keys).doesNotHaveDuplicates();
		// The keys are stored comma separated
		assertThat(keys).allSatisfy(key -> assertThat(key).isNotBlank().doesNotContain(","));
	}

	@ParameterizedTest
	@EnumSource(FieldModule.class)
	void everyFieldHasALabel(final FieldModule module) {
		assertThat(module.fields()).allSatisfy(f -> assertThat(f.getLabel()).as(f.getKey()).isNotBlank());
	}

	@ParameterizedTest
	@EnumSource(FieldModule.class)
	void everyFieldHasAGroupAndAGroupIsNotSplit(final FieldModule module) {
		assertThat(module.fields()).allSatisfy(f -> assertThat(f.getGroup()).as(f.getKey()).isNotBlank());

		// the settings page lists the groups in declaration order, so the fields of a group must be declared together
		final List<String> groupOrder = module.fields().stream().map(f -> f.getGroup()).distinct().toList();
		final List<String> groupRuns = new ArrayList<>();
		module.fields().forEach(f -> {
			if (groupRuns.isEmpty() || !groupRuns.getLast().equals(f.getGroup())) {
				groupRuns.add(f.getGroup());
			}
		});
		assertThat(groupRuns).isEqualTo(groupOrder);
	}

	@ParameterizedTest
	@EnumSource(FieldModule.class)
	void excelFieldsExistAsExcelColumnsOnTheExportDto(final FieldModule module) {
		if (module.getExportDto() == null) {
			// a module without an Excel export cannot map any field to an Excel column
			assertThat(module.fields()).allSatisfy(f -> assertThat(f.getExcelField()).as(module + "." + f.getKey()).isNull());
			return;
		}

		final Set<String> excelColumns = Arrays.stream(module.getExportDto().getDeclaredFields())
				.filter(f -> f.isAnnotationPresent(ExcelColumn.class))
				.map(Field::getName)
				.collect(Collectors.toSet());

		assertThat(module.fields())
				.filteredOn(f -> f.getExcelField() != null)
				.allSatisfy(f -> assertThat(excelColumns).as(module + "." + f.getKey()).contains(f.getExcelField()));
	}
}
