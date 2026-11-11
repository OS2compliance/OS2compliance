package dk.digitalidentity.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Convencience component for checking access permissions from Thymeleaf.
 * Each containing methods checks if user has access permission for a specific section
 */
@Component("accessEvaluator")
public class AccessEvaluator {
	
	/**
	 * True if the user has the section for the module the given relation type belongs to
	 */
	public boolean canAccess(final dk.digitalidentity.model.entity.enums.RelationType type) {
		return SecurityUtil.hasSectionFor(type);
	}

	public boolean canCreateAnalysis() {
		return SecurityUtil.canCreateAnalysis();
	}

	public boolean admin() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_ADMIN));
	}

	public boolean asset() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_ASSET));
	}

	public boolean configuration() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_CONFIGURATION));
	}

	public boolean incident() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_INCIDENT));
	}

	public boolean dashboard() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DASHBOARD));
	}

	public boolean dbs() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DBS));
	}

	public boolean dpia() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DPIA));
	}

	public boolean settings() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_SETTINGS));
	}

	public boolean document() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DOCUMENT));
	}

	public boolean register() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_REGISTER));
	}

	public boolean report() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_REPORT));
	}

	public boolean risk() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_RISK_ASSESSMENT));
	}

	public boolean standard() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_STANDARD));
	}

	public boolean supplier() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_SUPPLIER));
	}

	public boolean task() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_TASK));
	}
}
