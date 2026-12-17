package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Relatable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

public final class ApiProperties {

	private ApiProperties() {
	}

	/**
	 * Replaces the properties of an entity with the ones sent by a client. Properties with a managed key are written
	 * by OS2compliance itself, so they are kept as they are and cannot be set through the API.
	 */
	public static void replace(final Relatable owner, final Set<PropertyEO> requested, final Set<String> managedKeys) {
		owner.getProperties().removeIf(property -> !managedKeys.contains(property.getKey()));
		if (requested == null) {
			return;
		}
		requested.forEach(property -> {
			if (property.getKey() == null || property.getKey().isBlank() || property.getValue() == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A property needs a key and a value");
			}
			if (!managedKeys.contains(property.getKey())) {
				owner.getProperties().add(Property.builder().key(property.getKey()).value(property.getValue()).entity(owner).build());
			}
		});
	}
}
