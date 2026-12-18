package dk.digitalidentity.security.annotations.sections;

import dk.digitalidentity.security.Roles;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Kræver modul-rollen {@link Roles#SECTION_CONFIGURATION}. Se {@link RequireSection} for semantik.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@RequireSection(Roles.SECTION_CONFIGURATION)
public @interface RequireConfiguration {
}
