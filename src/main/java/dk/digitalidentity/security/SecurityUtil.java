package dk.digitalidentity.security;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.saml2.provider.service.authentication.Saml2AuthenticatedPrincipal;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static dk.digitalidentity.Constants.SYSTEM_USERID;

@Component
public class SecurityUtil {
    private static final String ATTRIBUTE_API_CLIENT = "apiClient";

    public record ApiClientIdentity(long id, String name) implements Serializable {
    }

    /** The API key behind the request, also when it acts on behalf of a user. */
    public static Optional<ApiClientIdentity> getApiClient() {
        if (!isLoggedIn()) {
            return Optional.empty();
        }
        final TokenUser tokenUser = (TokenUser) SecurityContextHolder.getContext().getAuthentication().getDetails();
        return Optional.ofNullable(tokenUser.getAttributes()).map(attributes -> (ApiClientIdentity) attributes.get(ATTRIBUTE_API_CLIENT));
    }

    public static boolean isLoggedIn() {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
			return false;
		}
        boolean hasDetails = SecurityContextHolder.getContext().getAuthentication().getDetails() != null;
        boolean tokenUser = SecurityContextHolder.getContext().getAuthentication().getDetails() instanceof TokenUser;
        return hasDetails && tokenUser;
    }

    public static String getLoggedInUserUuid() {
        if (!isLoggedIn()) {
            return null;
        }
        if (SecurityContextHolder.getContext().getAuthentication().getDetails() instanceof TokenUser tokenUser) {
            return tokenUser.getUsername();
        } else {
            throw new UsernameNotFoundException("Could not parse type of security details");
        }
    }

    // True for API calls not made on behalf of a user (authenticated as the SYSTEM_USERID principal) and background jobs
    // (no HTTP request, so no SecurityContext at all). False for a real human, logged in or named by an API client in On-Behalf-Of.
    public static boolean isSystemOrigin() {
        if (!isLoggedIn()) {
            return true;
        }
        return SYSTEM_USERID.equals(getLoggedInUserUuid());
    }

    public static void loginSystemUser(final List<SamlGrantedAuthority> authorities, final ApiClient client) {
        final TokenUser tokenUser = TokenUser.builder()
            .cvr("N/A")
            .authorities(authorities)
            .username(SYSTEM_USERID)
            .attributes(new HashMap<>())
            .build();

        tokenUser.getAttributes().put(RolePostProcessor.ATTRIBUTE_USERID, SYSTEM_USERID);
        tokenUser.getAttributes().put(RolePostProcessor.ATTRIBUTE_NAME, client.getName());
        tokenUser.getAttributes().put(ATTRIBUTE_API_CLIENT, new ApiClientIdentity(client.getId(), client.getName()));
        final UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(SYSTEM_USERID, "N/A", tokenUser.getAuthorities());
        token.setDetails(tokenUser);
        SecurityContextHolder.getContext().setAuthentication(token);
    }

    public static void loginApiUserOnBehalfOf(final User user, final ApiClient client) {
        final TokenUser tokenUser = TokenUser.builder()
            .cvr("N/A")
            .authorities(List.of(new SamlGrantedAuthority(Roles.AUTHENTICATED)))
            .username(user.getUuid())
            .attributes(new HashMap<>())
            .build();

        tokenUser.getAttributes().put(RolePostProcessor.ATTRIBUTE_USERID, user.getUserId());
        // The audit log shows this name, so it must also tell that the change came through the API client.
        tokenUser.getAttributes().put(RolePostProcessor.ATTRIBUTE_NAME, user.getName() + " (via " + Objects.requireNonNullElse(client.getName(), "API") + ")");
        tokenUser.getAttributes().put(ATTRIBUTE_API_CLIENT, new ApiClientIdentity(client.getId(), client.getName()));
        final UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(user.getUuid(), "N/A", tokenUser.getAuthorities());
        token.setDetails(tokenUser);
        SecurityContextHolder.getContext().setAuthentication(token);
    }

    public static boolean isUser() {
        if (!isLoggedIn()) {
            return false;
        }
        return isOperationAllowed(Roles.USER);
    }

	public static boolean canUpdateAllOrUser() {
		return isOperationAllowed(Roles.UPDATE_ALL) || isOperationAllowed(Roles.USER);
	}

	public static boolean canDeleteAllOrUser() {
		return isOperationAllowed(Roles.DELETE_ALL) || isOperationAllowed(Roles.USER);
	}

	public static boolean canCreateAnalysis() {
		return isOperationAllowed(Roles.CREATE_ALL) || (isOperationAllowed(Roles.CREATE_OWNER_ONLY) && !isLimitedUser());
	}

	public static boolean isLimitedUser() {
		if (!isLoggedIn()) {
			return false;
		}
		return isOperationAllowed(Roles.LIMITED_USER);
	}

    public static boolean isSuperUser() {
        if(!isLoggedIn()) {
            return false;
        }
        return isOperationAllowed(Roles.SUPER_USER);
    }

    public static boolean isAdministrator() {
        if (!isLoggedIn()) {
            return false;
        }
        return isOperationAllowed(Roles.ADMINISTRATOR);
    }

	public static boolean isAuthenticated() {
		if (!isLoggedIn()) {
			return false;
		}
		return isOperationAllowed(Roles.AUTHENTICATED);
	}

    public static String getPrincipalUuid () {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication.getPrincipal();
        if (principal instanceof String) {
            return (String) principal ;
        } else if (principal instanceof Saml2AuthenticatedPrincipal) {
            return NameIdParser.parseNameId(((Saml2AuthenticatedPrincipal) principal).getName())
                .orElseThrow(() -> new UsernameNotFoundException("Could not parse principal"));
        } else {
            throw new UsernameNotFoundException("instance of principal is of unknown type, when checking for super or own user");
        }
    }

	public static boolean isOperationAllowed(String role) {
		var authorities = SecurityContextHolder.getContext().getAuthentication().getAuthorities();
		return switch (role) {
			case Roles.UPDATE_OWNER_ONLY -> authorities.stream().anyMatch(a -> a.getAuthority().equals(Roles.UPDATE_OWNER_ONLY) || a.getAuthority().equals(Roles.UPDATE_ALL));
			case Roles.CREATE_OWNER_ONLY ->authorities.stream().anyMatch(a -> a.getAuthority().equals(Roles.CREATE_OWNER_ONLY) || a.getAuthority().equals(Roles.CREATE_ALL));
			case Roles.DELETE_OWNER_ONLY -> authorities.stream().anyMatch(a -> a.getAuthority().equals(Roles.DELETE_OWNER_ONLY) || a.getAuthority().equals(Roles.DELETE_ALL));
			case Roles.READ_OWNER_ONLY -> authorities.stream().anyMatch(a -> a.getAuthority().equals(Roles.READ_OWNER_ONLY) || a.getAuthority().equals(Roles.READ_ALL));
			default -> authorities.stream().anyMatch(a -> a.getAuthority().equals(role));
		};
	}

	/**
	 * For endpoints that need several modules at once (all-of). Section annotations are any-of, so the extra
	 * module is checked explicitly instead of stacking annotations.
	 */
	public static void requireSection(final String sectionRole) {
		if (!isOperationAllowed(sectionRole)) {
			throw new AccessDeniedException("Ingen adgang til modulet");
		}
	}

	public static Set<String> getSectionRoles() {
		return Set.of(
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
	}

	public static boolean hasSectionFor(final RelationType type) {
		final String section = switch (type) {
			case SUPPLIER -> Roles.SECTION_SUPPLIER;
			case TASK, TASK_LOG -> Roles.SECTION_TASK;
			case DOCUMENT -> Roles.SECTION_DOCUMENT;
			case REGISTER -> Roles.SECTION_REGISTER;
			case ASSET -> Roles.SECTION_ASSET;
			case STANDARD_SECTION -> Roles.SECTION_STANDARD;
			case THREAT_ASSESSMENT, THREAT_ASSESSMENT_RESPONSE -> Roles.SECTION_RISK_ASSESSMENT;
			case DBSASSET, DBSOVERSIGHT -> Roles.SECTION_DBS;
			case INCIDENT -> Roles.SECTION_INCIDENT;
			case DPIA -> Roles.SECTION_DPIA;
			case CONTACT, PRECAUTION -> null;
		};
		return section == null || isOperationAllowed(section);
	}

	public static Set<String> getAdminRoles () {
		return Set.of(
				Roles.ADMINISTRATOR,
				Roles.SUPER_USER,
				Roles.CREATE_ALL,
				Roles.READ_ALL,
				Roles.UPDATE_ALL,
				Roles.DELETE_ALL,

				Roles.SECTION_DASHBOARD,
				Roles.SECTION_STANDARD,
				Roles.SECTION_REGISTER,
				Roles.SECTION_ASSET,
				Roles.SECTION_DBS,
				Roles.SECTION_SUPPLIER,
				Roles.SECTION_RISK_ASSESSMENT,
				Roles.SECTION_DPIA,
				Roles.SECTION_CONFIGURATION,
				Roles.SECTION_DOCUMENT,
				Roles.SECTION_TASK,
				Roles.SECTION_REPORT,
				Roles.SECTION_ADMIN,
				Roles.SECTION_SETTINGS,
				Roles.SECTION_INCIDENT
		);
	}

	public static Set<String> getSuperUserRoles () {
		return Set.of(
				Roles.SUPER_USER,
				Roles.CREATE_ALL,
				Roles.READ_ALL,
				Roles.UPDATE_ALL,
				Roles.DELETE_ALL,

				Roles.SECTION_DASHBOARD,
				Roles.SECTION_STANDARD,
				Roles.SECTION_REGISTER,
				Roles.SECTION_ASSET,
				Roles.SECTION_DBS,
				Roles.SECTION_SUPPLIER,
				Roles.SECTION_RISK_ASSESSMENT,
				Roles.SECTION_DPIA,
				Roles.SECTION_CONFIGURATION,
				Roles.SECTION_DOCUMENT,
				Roles.SECTION_TASK,
				Roles.SECTION_REPORT,
				Roles.SECTION_INCIDENT
		);

	}

	public static Set<String> getUserRoles () {
		return Set.of(
				Roles.USER,

				Roles.CREATE_OWNER_ONLY,
				Roles.READ_OWNER_ONLY,
				Roles.UPDATE_OWNER_ONLY,
				Roles.DELETE_OWNER_ONLY,

				Roles.SECTION_DASHBOARD,
				Roles.SECTION_STANDARD,
				Roles.SECTION_REGISTER,
				Roles.SECTION_ASSET,
				Roles.SECTION_SUPPLIER,
				Roles.SECTION_RISK_ASSESSMENT,
				Roles.SECTION_DPIA,
				Roles.SECTION_DOCUMENT,
				Roles.SECTION_TASK,
				Roles.SECTION_REPORT
				);
	}

	public static Set<String> getLimitedUserRoles () {
		return Set.of(
				Roles.LIMITED_USER,

				Roles.READ_OWNER_ONLY,
				Roles.UPDATE_OWNER_ONLY,
				Roles.CREATE_OWNER_ONLY,

				Roles.SECTION_DASHBOARD,
				Roles.SECTION_REGISTER,
				Roles.SECTION_ASSET,
				Roles.SECTION_RISK_ASSESSMENT,
				Roles.SECTION_DPIA,
				Roles.SECTION_TASK
				);
	}

	public static Set<String> getReadOnlyUserRoles () {
		return Set.of(
				Roles.READ_ONLY_USER,

				Roles.READ_ALL,

				Roles.SECTION_STANDARD,
				Roles.SECTION_REGISTER,
				Roles.SECTION_ASSET,
				Roles.SECTION_SUPPLIER,
				Roles.SECTION_RISK_ASSESSMENT,
				Roles.SECTION_DPIA,
				Roles.SECTION_DOCUMENT,
				Roles.SECTION_TASK
		);
	}

	public static String getUserRoleString() {
		if (!SecurityUtil.isLoggedIn()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}

		List<String> roles = new ArrayList<>();
		if (isAdministrator()) {
			roles.add("Administrator");
		}
		if (isSuperUser()) {
			roles.add("Superbruger");
		}
		if (isUser()) {
			roles.add("Bruger");
		}
		if (isLimitedUser()) {
			roles.add("Begrænset bruger");
		}

		return String.join(", ", roles);
	}



}
