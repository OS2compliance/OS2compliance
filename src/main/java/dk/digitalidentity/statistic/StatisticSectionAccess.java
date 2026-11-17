package dk.digitalidentity.statistic;

import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Statistics are shared between modules, so the statistic endpoints check the section of the entity (or the dashboard)
 * a chart exposes. This is the single place that maps a statistic entity/section name to its module.
 */
public final class StatisticSectionAccess {
	private static final Map<String, RelationType> ENTITY_TYPES = Map.of(
			"asset", RelationType.ASSET,
			"incident", RelationType.INCIDENT,
			"task", RelationType.TASK,
			"dpia", RelationType.DPIA,
			"threatassessment", RelationType.THREAT_ASSESSMENT
	);

	private StatisticSectionAccess() {
	}

	/**
	 * @param name a statistic entity name or page section, case-insensitive ("asset", "threatAssessment", "dashboard", ...)
	 * @throws ResponseStatusException 403 if the user lacks the module the name belongs to
	 */
	public static void ensureSectionFor(final String name) {
		final String key = name.toLowerCase();
		final RelationType type = ENTITY_TYPES.get(key);
		final boolean allowed = type != null
				? SecurityUtil.hasSectionFor(type)
				: !"dashboard".equals(key) || SecurityUtil.isOperationAllowed(Roles.SECTION_DASHBOARD);
		if (!allowed) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
	}
}
