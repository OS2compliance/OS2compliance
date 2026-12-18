package dk.digitalidentity.security;

import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.samlmodule.model.TokenUser;
import dk.digitalidentity.service.AuditLogService;
import dk.digitalidentity.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class RolePostProcessorSectionTest {
	private static final String UUID = "8c3e3251-a9b1-45bd-af57-f5c202cca97b";

	@Test
	void userWithoutDirectSectionsKeepsTheDefaultSectionsOfTheBaseRole() {
		assertThat(login(Set.of(), "ROLE_adgang")).containsAll(SecurityUtil.getUserRoles());
	}

	@Test
	void userWithOneSectionOnlyGetsThatSection() {
		for (final String section : SecurityUtil.getSectionRoles()) {
			final Set<String> roles = login(Set.of(), "ROLE_adgang", section);

			assertThat(sectionsIn(roles)).as(section).containsExactly(section);
			// CRUD-niveauet følger stadig grundrollen
			assertThat(roles).contains(Roles.USER, Roles.READ_OWNER_ONLY, Roles.UPDATE_OWNER_ONLY);
		}
	}

	@Test
	void multipleSectionsAreCombined() {
		assertThat(sectionsIn(login(Set.of(), "ROLE_læs_kun", Roles.SECTION_DPIA, Roles.SECTION_ASSET)))
				.containsExactlyInAnyOrder(Roles.SECTION_DPIA, Roles.SECTION_ASSET);
	}

	@Test
	void sectionStoredOnTheUserAlsoLimitsTheUser() {
		final Set<String> roles = login(Set.of(Roles.SECTION_TASK), "ROLE_adgang");
		assertThat(sectionsIn(roles)).containsExactly(Roles.SECTION_TASK);
	}

	@Test
	void administratorAndSuperuserAreUnaffected() {
		assertThat(login(Set.of(), "ROLE_administrator", Roles.SECTION_DPIA)).containsAll(SecurityUtil.getAdminRoles());
		assertThat(login(Set.of(), "ROLE_forandre", Roles.SECTION_DPIA)).containsAll(SecurityUtil.getSuperUserRoles());
	}

	private static Set<String> sectionsIn(final Set<String> roles) {
		return roles.stream().filter(SecurityUtil.getSectionRoles()::contains).collect(Collectors.toSet());
	}

	private Set<String> login(final Set<String> databaseRoles, final String... samlRoles) {
		final OS2complianceConfiguration configuration = new OS2complianceConfiguration();
		configuration.setAuthorityAdministrator("ROLE_administrator");
		configuration.setAuthoritySuperuser("ROLE_forandre");
		configuration.setAuthorityUser("ROLE_adgang");
		configuration.setAuthorityLimitedUser("ROLE_begrænset");
		configuration.setAuthorityReadOnlyUser("ROLE_læs_kun");

		final UserService userService = Mockito.mock(UserService.class);
		when(userService.findByUuid(UUID)).thenReturn(Optional.of(User.builder().uuid(UUID).name("Test").roles(new HashSet<>(databaseRoles)).build()));
		final RolePostProcessor processor = new RolePostProcessor(configuration, userService, Mockito.mock(AuditLogService.class));

		final TokenUser tokenUser = TokenUser.builder()
				.username(UUID)
				.attributes(new HashMap<>())
				.authorities(Arrays.stream(samlRoles).map(SamlGrantedAuthority::new).collect(Collectors.toList()))
				.build();
		processor.process(tokenUser);
		return tokenUser.getAuthorities().stream().map(SamlGrantedAuthority::getAuthority).collect(Collectors.toSet());
	}
}
