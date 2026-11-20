package dk.digitalidentity.security;

import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.SamlLoginPostProcessor;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.service.AuditLogService;
import dk.digitalidentity.service.UserService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@Transactional
@RequiredArgsConstructor
public class RolePostProcessor implements SamlLoginPostProcessor {
	public static final String ATTRIBUTE_USERID = "ATTRIBUTE_USERID";
	public static final String ATTRIBUTE_USER_UUID = "ATTRIBUTE_USER_UUID";
	public static final String ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
	private final OS2complianceConfiguration configuration;
	private final UserService userService;
	private final AuditLogService auditLogService;

	@Override
	public void process(final TokenUser tokenUser) {
		final String principal = tokenUser.getUsername();
		// C=DK,O=29189714,CN=Kaspar Bach Pedersen,Serial=8c3e3251-a9b1-45bd-af57-f5c202cca97b
		log.info("Principal: " + principal);
		final User user = extractUser(principal);
		auditLogService.logLogin(user.getUuid(), user.getName());

		tokenUser.getAttributes().put(ATTRIBUTE_USER_UUID, user.getUuid());
		tokenUser.getAttributes().put(ATTRIBUTE_USERID, user.getUserId());
		tokenUser.getAttributes().put(ATTRIBUTE_NAME, user.getName());
		tokenUser.setUsername(user.getUuid());

		final Set<String> granted = new HashSet<>();
		final Set<String> directSections = new HashSet<>();
		boolean unrestricted = false;
		for (final var a : tokenUser.getAuthorities()) {
			if (configuration.getAuthorityAdministrator().equals(a.getAuthority())) {
				// Admins has access to everything
				granted.addAll(SecurityUtil.getAdminRoles());
				unrestricted = true;
			}
			else if (configuration.getAuthoritySuperuser().equals(a.getAuthority())) {
				// Superusers can: create, update and delete limited parts of the system
				granted.addAll(SecurityUtil.getSuperUserRoles());
				unrestricted = true;
			}
			else if (configuration.getAuthorityUser().equals(a.getAuthority())) {
				// Users can read limited parts of the app.
				// They can Delete and Update ONLY if they are responsible for the entity
				granted.addAll(SecurityUtil.getUserRoles());
			}
			else if (configuration.getAuthorityLimitedUser().equals(a.getAuthority())) {
				// Limited users can read very limited parts of the app.
				// They can Create, Delete and Update ONLY if they are responsible for the entity
				granted.addAll(SecurityUtil.getLimitedUserRoles());
			} else if (configuration.getAuthorityReadOnlyUser().equals(a.getAuthority())) {
				// Read only users can see everything in a subsection of the system, but has no rights to modify
				granted.addAll(SecurityUtil.getReadOnlyUserRoles());
			}
			if (SecurityUtil.getSectionRoles().contains(a.getAuthority())) {
				// SECTION-rolle tildelt direkte (fx fra FK-adgangsstyring)
				directSections.add(a.getAuthority());
			}
		}

		// ROLE_read_only is not granted by the IdP-role alone anywhere the database can see it, so mirror it on the user.
		// That lets user pickers exclude read-only users (they cannot be responsible) with a plain query.
		// A user who also has another base role (e.g. both Bruger and Læseadgang) can still be responsible, so the marker
		// is only set when read-only is the only base role.
		final boolean hasReadOnlyRole = tokenUser.getAuthorities().stream()
				.anyMatch(a -> configuration.getAuthorityReadOnlyUser().equals(a.getAuthority()));
		final boolean hasOtherBaseRole = tokenUser.getAuthorities().stream()
				.anyMatch(a -> Set.of(configuration.getAuthorityAdministrator(), configuration.getAuthoritySuperuser(),
						configuration.getAuthorityUser(), configuration.getAuthorityLimitedUser()).contains(a.getAuthority()));
		syncReadOnlyMarker(user, hasReadOnlyRole && !hasOtherBaseRole);

		// Roles coming directly from the database. SECTION-roller herfra tæller som direkte tildelte.
		final Set<String> databaseRoles = user.getRoles() == null ? Set.of() : user.getRoles();
		databaseRoles.stream().filter(r -> SecurityUtil.getSectionRoles().contains(r)).forEach(directSections::add);
		granted.addAll(databaseRoles.stream().filter(r -> !SecurityUtil.getSectionRoles().contains(r)).toList());

		// Direkte tildelte SECTION-roller erstatter grundrollens standardsæt, så brugeren kun ser de moduler.
		// Administrator og Superbruger påvirkes ikke.
		if (!unrestricted && !directSections.isEmpty()) {
			granted.removeAll(SecurityUtil.getSectionRoles());
			granted.addAll(directSections);
		}

		final Set<SamlGrantedAuthority> authorities = granted.stream()
				.map(SamlGrantedAuthority::new)
				.collect(Collectors.toCollection(HashSet::new));
		authorities.add(new SamlGrantedAuthority(Roles.AUTHENTICATED));
		tokenUser.setAuthorities(authorities);
	}

	private void syncReadOnlyMarker(final User user, final boolean readOnly) {
		final Set<String> roles = new HashSet<>(user.getRoles() == null ? Set.of() : user.getRoles());
		final boolean changed = readOnly ? roles.add(Roles.READ_ONLY_USER) : roles.remove(Roles.READ_ONLY_USER);
		if (changed) {
			user.setRoles(roles);
		}
	}

	private User extractUser(final String principal) {
		final Optional<String> uuidOptional = NameIdParser.parseNameId(principal);
		return uuidOptional.map(uuid -> userService.findByUuid(uuid)
						.orElseThrow(() -> new UsernameNotFoundException("Brugeren for principal " + principal + " blev ikke fundet")))
				.orElseThrow(() -> new UsernameNotFoundException("Principal '" + principal + "' kunne ikke parses"));
	}
}
