package dk.digitalidentity.model.entity.enums.modules;

import lombok.Getter;

@Getter
public enum FieldLock {
	REQUIRED("Feltet er obligatorisk"),
	CALCULATION("Løsningen beregner på feltet"),
	DRIVES_TASKS("Feltet styrer opgaver og frister"),
	SYNCED("Feltet synkroniseres med en integration");

	private final String reason;
	FieldLock(String reason) {
		this.reason = reason;
	}
}
