package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

import java.util.List;
import java.util.function.Supplier;

@Getter
public enum FieldModule {
	ASSET("Aktiver", AssetField::values, AssetDTO.class);

	private final String label;
	private final Supplier<ConfigurableField[]> fields;
	private final Class<?> exportDto;

	FieldModule(String label, Supplier<ConfigurableField[]> fields, Class<?> exportDto) {
		this.label = label;
		this.fields = fields;
		this.exportDto = exportDto;
	}

	public List<ConfigurableField> fields() {
		return List.of(fields.get());
	}

	public ConfigurableField field(String key) {
		return fields().stream().filter(f -> f.getKey().equals(key)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Ukendt felt " + name() + "." + key));
	}

	public String settingKey() {
		return "hiddenFields." + name();
	}
}
