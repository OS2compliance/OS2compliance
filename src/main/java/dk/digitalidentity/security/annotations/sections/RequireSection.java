package dk.digitalidentity.security.annotations.sections;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Meta-annotation for modul-annotationerne ({@code @RequireAsset}, {@code @RequireDPIA}, ...).
 * <p>
 * Modul-adgang håndhæves af {@link dk.digitalidentity.security.SectionAccessInterceptor} og ikke via
 * {@code @PreAuthorize}. Spring Security lader nemlig en {@code @PreAuthorize} på metoden (fx {@code @RequireUpdateAll})
 * erstatte den på klassen, så modul-tjekket på controller-klassen blev aldrig evalueret for de fleste endpoints.
 * <p>
 * Regler:
 * <ul>
 *     <li>Står der modul-annotationer på metoden, bruges de; ellers bruges dem på controller-klassen.</li>
 *     <li>Flere modul-annotationer på samme element betyder "adgang til mindst ét af modulerne".</li>
 *     <li>CRUD-annotationerne ({@code @RequireReadOwnerOnly} osv.) evalueres uafhængigt af modul-tjekket.</li>
 * </ul>
 */
@Target(ElementType.ANNOTATION_TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireSection {
	/** Modul-rollen, fx {@link dk.digitalidentity.security.Roles#SECTION_ASSET}. */
	String value();
}
