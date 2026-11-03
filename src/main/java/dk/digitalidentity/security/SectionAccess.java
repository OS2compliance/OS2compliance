package dk.digitalidentity.security;

import dk.digitalidentity.model.entity.enums.RelationType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hjælpemetoder til modul-afgrænsning (SECTION-roller).
 */
public final class SectionAccess {

	/** Alle SECTION-roller. */
	public static final Set<String> ALL_SECTIONS = Set.of(
			Roles.SECTION_DASHBOARD,
			Roles.SECTION_STANDARD,
			Roles.SECTION_REGISTER,
			Roles.SECTION_ASSET,
			Roles.SECTION_DBS,
			Roles.SECTION_SUPPLIER,
			Roles.SECTION_RISK_ASSESSMENT,
			Roles.SECTION_DPIA,
			Roles.SECTION_DOCUMENT,
			Roles.SECTION_TASK,
			Roles.SECTION_INCIDENT,
			Roles.SECTION_CONFIGURATION,
			Roles.SECTION_REPORT,
			Roles.SECTION_ADMIN,
			Roles.SECTION_SETTINGS
	);

	private static final Map<RelationType, String> RELATION_TYPE_SECTIONS = Map.ofEntries(
			Map.entry(RelationType.SUPPLIER, Roles.SECTION_SUPPLIER),
			Map.entry(RelationType.TASK, Roles.SECTION_TASK),
			Map.entry(RelationType.TASK_LOG, Roles.SECTION_TASK),
			Map.entry(RelationType.DOCUMENT, Roles.SECTION_DOCUMENT),
			Map.entry(RelationType.REGISTER, Roles.SECTION_REGISTER),
			Map.entry(RelationType.ASSET, Roles.SECTION_ASSET),
			Map.entry(RelationType.STANDARD_SECTION, Roles.SECTION_STANDARD),
			Map.entry(RelationType.THREAT_ASSESSMENT, Roles.SECTION_RISK_ASSESSMENT),
			Map.entry(RelationType.THREAT_ASSESSMENT_RESPONSE, Roles.SECTION_RISK_ASSESSMENT),
			Map.entry(RelationType.DBSASSET, Roles.SECTION_DBS),
			Map.entry(RelationType.DBSOVERSIGHT, Roles.SECTION_DBS),
			Map.entry(RelationType.INCIDENT, Roles.SECTION_INCIDENT),
			Map.entry(RelationType.DPIA, Roles.SECTION_DPIA)
			// CONTACT og PRECAUTION er fælles kataloger og er ikke modul-afgrænsede.
	);

	private SectionAccess() {
	}

	/**
	 * Har brugeren fået SECTION-roller direkte, er det præcis dem brugeren har adgang til: grundrollens
	 * standardsæt af SECTION-roller fjernes, mens grundrollens øvrige roller (CRUD-niveau mv.) bevares.
	 * Uden direkte SECTION-roller bruges grundrollens standardsæt uændret.
	 *
	 * @param grantedRoles   roller givet af grundrollen (fx {@link SecurityUtil#getUserRoles()})
	 * @param directSections SECTION-roller brugeren har fået direkte
	 */
	public static Set<String> applyDirectSections(final Set<String> grantedRoles, final Set<String> directSections) {
		if (directSections.isEmpty()) {
			return grantedRoles;
		}
		final Set<String> result = grantedRoles.stream()
				.filter(role -> !ALL_SECTIONS.contains(role))
				.collect(Collectors.toCollection(HashSet::new));
		result.addAll(directSections);
		return result;
	}

	/** Den SECTION-rolle der kræves for at se en entitet af den givne type, eller null hvis typen ikke er modul-afgrænset. */
	public static String sectionFor(final RelationType type) {
		return RELATION_TYPE_SECTIONS.get(type);
	}

	public static boolean hasSection(final String sectionRole) {
		final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null) {
			return false;
		}
		return hasAnySection(authentication, List.of(sectionRole));
	}

	public static boolean hasAnySection(final Authentication authentication, final Collection<String> sectionRoles) {
		return authentication.getAuthorities().stream()
				.anyMatch(a -> sectionRoles.contains(a.getAuthority()));
	}

	/** Om den indloggede bruger må se entiteter af den givne type. */
	public static boolean canSee(final RelationType type) {
		final String section = sectionFor(type);
		return section == null || hasSection(section);
	}

	/** De typer (af de angivne, eller alle hvis tom) som den indloggede bruger må se. */
	public static List<RelationType> visibleTypes(final Collection<RelationType> requested) {
		final Collection<RelationType> candidates = (requested == null || requested.isEmpty())
				? Arrays.asList(RelationType.values())
				: requested;
		return candidates.stream().filter(SectionAccess::canSee).distinct().toList();
	}
}
