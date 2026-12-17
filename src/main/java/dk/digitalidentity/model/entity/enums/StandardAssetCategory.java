package dk.digitalidentity.model.entity.enums;

import dk.digitalidentity.model.entity.ChoiceValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.Optional;

/**
 * The categories that came with OS2compliance before category became a choice list. The API keeps addressing
 * them by these names, also when a municipality has renamed them.
 */
@Getter
public enum StandardAssetCategory {
	GREEN("asset-category-green-123456"),
	YELLOW("asset-category-yellow-123456"),
	RED("asset-category-red-123456"),
	WHITE("asset-category-white-123456");

	private final String identifier;

	StandardAssetCategory(final String identifier) {
		this.identifier = identifier;
	}

	public static Optional<StandardAssetCategory> fromApiName(final String name) {
		if (name == null) {
			return Optional.empty();
		}
		return Arrays.stream(values())
				.filter(category -> category.name().equalsIgnoreCase(name.trim()))
				.findFirst();
	}

	public static String apiNameOf(final ChoiceValue value) {
		return Arrays.stream(values())
				.filter(category -> category.identifier.equals(value.getIdentifier()))
				.findFirst()
				.map(Enum::name)
				.orElse(value.getCaption());
	}
}
