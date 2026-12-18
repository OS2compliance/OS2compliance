package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.controller.rest.PrecautionRestController;
import dk.digitalidentity.controller.rest.SupplierRestController;
import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.dto.DPIAExportDTO;
import dk.digitalidentity.model.dto.DocumentDTO;
import dk.digitalidentity.model.dto.RegisterDTO;
import dk.digitalidentity.model.dto.RiskDTO;
import dk.digitalidentity.model.dto.TaskDTO;
import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.function.Supplier;

@Getter
public enum FieldModule {
	ASSET("Aktiver", AssetField::values, AssetDTO.class),
	REGISTER("Fortegnelser", RegisterField::values, RegisterDTO.class),
	TASK("Opgaver", TaskField::values, TaskDTO.class),
	THREAT_ASSESSMENT("Risikovurderinger", ThreatAssessmentField::values, RiskDTO.class),
	SUPPLIER("Leverandører", SupplierField::values, SupplierRestController.SupplierGridDTO.class),
	DOCUMENT("Dokumenter", DocumentField::values, DocumentDTO.class),
	STANDARD("Standarder", StandardField::values, null),
	DPIA("Konsekvensanalyser", DpiaField::values, DPIAExportDTO.class),
	PRECAUTION("Foranstaltninger", PrecautionField::values, PrecautionRestController.PrecautionListExportDTO.class);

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

	/** The fields by group, groups and fields in declaration order. */
	public Map<String, List<ConfigurableField>> groupedFields() {
		return fields().stream().collect(Collectors.groupingBy(ConfigurableField::getGroup, LinkedHashMap::new, Collectors.toList()));
	}

	public ConfigurableField field(String key) {
		return fields().stream().filter(f -> f.getKey().equals(key)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Ukendt felt " + name() + "." + key));
	}

	public String settingKey() {
		return "hiddenFields." + name();
	}
}
