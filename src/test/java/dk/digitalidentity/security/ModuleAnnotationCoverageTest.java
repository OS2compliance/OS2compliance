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
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sikrer at alle MVC/REST-endpoints er modul-afgrænsede, så en rolle afgrænset til ét modul ikke kan nå de andre.
 * Nye controllere skal enten have en modul-annotation eller tilføjes til {@link #SHARED} med en begrundelse.
 */
class ModuleAnnotationCoverageTest {

	/** Fælles endpoints der bruges på tværs af moduler og derfor ikke er afgrænset til ét modul. */
	private static final Set<String> SHARED = Set.of(
			"DefaultController",          // dashboard + fejlsider; faner filtreres i templaten
			"SearchController",           // resultater filtreres i GlobalSearchService
			"SearchRestController",       // resultater filtreres i GlobalSearchService
			"RelatableController",        // tilføj/fjern relationer fra alle moduler
			"RelatableRestController",    // autocomplete filtreres pr. modul
			"FileController",             // billeder i editorer
			"FileRestController",
			"SigningController",          // signering af risikovurderinger/DPIA'er via link
			"CvrRestController",
			"KitosRestController",
			"MeasuresRestController",
			"OrganisationRestController",
			"UserRestController",
			"StatisticController",
			"StatisticRestController"
	);

	@Test
	void everyEndpointIsGuardedByAModule() throws Exception {
		final List<String> unguarded = new ArrayList<>();
		for (final Class<?> controller : controllers()) {
			if (SHARED.contains(controller.getSimpleName())) {
				continue;
			}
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

	@Test
	void modulesAreGuardedByTheirOwnSection() throws Exception {
		final Map<String, String> expected = Map.ofEntries(
				Map.entry("StandardController", Roles.SECTION_STANDARD),
				Map.entry("RegisterController", Roles.SECTION_REGISTER),
				Map.entry("AssetsController", Roles.SECTION_ASSET),
				Map.entry("DBSAssetsController", Roles.SECTION_DBS),
				Map.entry("DBSOversightsController", Roles.SECTION_DBS),
				Map.entry("SupplierController", Roles.SECTION_SUPPLIER),
				Map.entry("RiskController", Roles.SECTION_RISK_ASSESSMENT),
				Map.entry("DPIAController", Roles.SECTION_DPIA),
				Map.entry("DocumentsController", Roles.SECTION_DOCUMENT),
				Map.entry("TasksController", Roles.SECTION_TASK),
				Map.entry("IncidentController", Roles.SECTION_INCIDENT),
				Map.entry("IncidentRestController", Roles.SECTION_INCIDENT)
		);
		for (final Class<?> controller : controllers()) {
			final String section = expected.get(controller.getSimpleName());
			if (section == null) {
				continue;
			}
			// Object#toString har ingen annotationer, så kun klassens modul-krav bliver fundet
			assertThat(SectionAccessInterceptor.resolveRequiredSections(Object.class.getMethod("toString"), controller))
					.as(controller.getSimpleName())
					.containsExactly(section);
		}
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
