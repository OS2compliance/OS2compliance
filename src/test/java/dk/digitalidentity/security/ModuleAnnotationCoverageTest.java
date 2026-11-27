package dk.digitalidentity.security;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sikrer at alle MVC/REST-endpoints er modul-afgrænsede, så en rolle afgrænset til ét modul ikke kan nå de andre.
 * Nye controllere skal enten have en modul-annotation eller {@code @RequireNoSection}.
 */
class ModuleAnnotationCoverageTest {

	@Test
	void everyEndpointIsGuardedByAModule() throws Exception {
		final List<String> unguarded = new ArrayList<>();
		for (final Class<?> controller : controllers()) {
			for (final Method method : controller.getDeclaredMethods()) {
				if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)
						&& !SectionAccessInterceptor.isExempt(method, controller)
						&& SectionAccessInterceptor.resolveRequiredSections(method, controller).isEmpty()) {
					unguarded.add(controller.getSimpleName() + "#" + method.getName());
				}
			}
		}
		assertThat(unguarded).as("Endpoints uden modul-annotation").isEmpty();
	}

	private static List<Class<?>> controllers() throws ClassNotFoundException {
		final ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
		final List<Class<?>> result = new ArrayList<>();
		for (final String pkg : List.of("dk.digitalidentity.controller.mvc", "dk.digitalidentity.controller.rest")) {
			for (final var candidate : scanner.findCandidateComponents(pkg)) {
				result.add(Class.forName(candidate.getBeanClassName()));
			}
		}
		assertThat(result).isNotEmpty();
		return result;
	}
}
