package dk.digitalidentity.model.entity.enums;

import dk.digitalidentity.model.entity.ChoiceValue;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class StandardAssetCategoryTest {

	@Test
	void findsTheOriginalCategoriesByApiNameIgnoringCase() {
		assertThat(StandardAssetCategory.fromApiName("GREEN")).contains(StandardAssetCategory.GREEN);
		assertThat(StandardAssetCategory.fromApiName("yellow")).contains(StandardAssetCategory.YELLOW);
		assertThat(StandardAssetCategory.fromApiName(" White ")).contains(StandardAssetCategory.WHITE);
		assertThat(StandardAssetCategory.fromApiName("Red")).contains(StandardAssetCategory.RED);
	}

	@Test
	void doesNotKnowOtherNames() {
		assertThat(StandardAssetCategory.fromApiName("Blå")).isEmpty();
		assertThat(StandardAssetCategory.fromApiName("")).isEmpty();
		assertThat(StandardAssetCategory.fromApiName(null)).isEmpty();
	}

	@Test
	void identifiersAreUnique() {
		final long distinct = Arrays.stream(StandardAssetCategory.values())
				.map(StandardAssetCategory::getIdentifier)
				.collect(Collectors.toSet())
				.size();

		assertThat(distinct).isEqualTo(StandardAssetCategory.values().length);
	}

	@Test
	void originalCategoryKeepsItsApiNameWhenRenamed() {
		final ChoiceValue renamed = ChoiceValue.builder().identifier("asset-category-green-123456").caption("Lav risiko").build();

		assertThat(StandardAssetCategory.apiNameOf(renamed)).isEqualTo("GREEN");
	}

	@Test
	void otherCategoryIsNamedByItsCaption() {
		final ChoiceValue custom = ChoiceValue.builder().identifier("asset-category-blue-1").caption("Blå").build();

		assertThat(StandardAssetCategory.apiNameOf(custom)).isEqualTo("Blå");
	}
}
