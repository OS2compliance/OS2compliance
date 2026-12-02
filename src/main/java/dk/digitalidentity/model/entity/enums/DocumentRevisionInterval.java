package dk.digitalidentity.model.entity.enums;

import lombok.Getter;

@Getter
public enum DocumentRevisionInterval {
    NONE("Ingen"),
    HALF_YEARLY("Halvårligt"),
    YEARLY("Årlig"),
    EVERY_SECOND_YEAR("Hvert 2. år"),
    EVERY_THIRD_YEAR("Hvert 3. år"),
    EVERY_FOURTH_YEAR("Hvert 4. år");

    private final String message;

    DocumentRevisionInterval(final String message) {
        this.message = message;
    }

}
