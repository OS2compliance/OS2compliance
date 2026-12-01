package dk.digitalidentity.model.entity.enums.modules;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.Arrays;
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
	void excelFieldsExistAsExcelColumnsOnTheExportDto(final FieldModule module) {
		final Set<String> excelColumns = Arrays.stream(module.getExportDto().getDeclaredFields())
				.filter(f -> f.isAnnotationPresent(ExcelColumn.class))
				.map(Field::getName)
				.collect(Collectors.toSet());

		assertThat(module.fields())
				.filteredOn(f -> f.getExcelField() != null)
				.allSatisfy(f -> assertThat(excelColumns).as(module + "." + f.getKey()).contains(f.getExcelField()));
	}
}
