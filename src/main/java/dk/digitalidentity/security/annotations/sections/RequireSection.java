package dk.digitalidentity.security.annotations.sections;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Meta-annotation for module-annotations ({@code @RequireAsset}, {@code @RequireDPIA}, ...).
 */
@Target(ElementType.ANNOTATION_TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireSection {
	String value();
}
