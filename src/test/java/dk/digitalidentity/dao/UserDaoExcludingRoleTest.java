package dk.digitalidentity.dao;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.security.Roles;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The role column is a comma separated string behind a converter, so the exclusion queries are verified against the real database.
 */
class UserDaoExcludingRoleTest extends BaseIntegrationTest {
	private static final List<String> UUIDS = List.of("excl-role-none", "excl-role-other", "excl-role-readonly", "excl-role-readonly-multi", "excl-role-lookalike", "excl-role-inactive");

	@Autowired
	private UserDao userDao;

	@BeforeEach
	void setup() {
		userDao.save(user("excl-role-none", true, null));
		userDao.save(user("excl-role-other", true, Set.of(Roles.READ_ALL)));
		userDao.save(user("excl-role-readonly", true, Set.of(Roles.READ_ONLY_USER)));
		userDao.save(user("excl-role-readonly-multi", true, Set.of(Roles.READ_ALL, Roles.READ_ONLY_USER)));
		userDao.save(user("excl-role-lookalike", true, Set.of(Roles.READ_ONLY_USER + "_extra")));
		userDao.save(user("excl-role-inactive", false, Set.of(Roles.READ_ALL)));
	}

	@AfterEach
	void tearDown() {
		UUIDS.forEach(userDao::deleteById);
	}

	@Test
	void excludesOnlyActiveUsersWithExactlyThatRole() {
		final List<String> uuids = userDao.findAllByActiveTrueExcludingRole(Roles.READ_ONLY_USER, PageRequest.of(0, 100)).stream()
				.map(User::getUuid).filter(UUIDS::contains).toList();

		assertThat(uuids).containsExactlyInAnyOrder("excl-role-none", "excl-role-other", "excl-role-lookalike");
	}

	@Test
	void searchExcludesTheRoleToo() {
		final List<String> uuids = userDao.searchForUserExcludingRole("%excl-role%", Roles.READ_ONLY_USER, PageRequest.of(0, 100)).stream()
				.map(User::getUuid).toList();

		assertThat(uuids).containsExactlyInAnyOrder("excl-role-none", "excl-role-other", "excl-role-lookalike");
	}

	private static User user(final String uuid, final boolean active, final Set<String> roles) {
		return User.builder().uuid(uuid).userId(uuid).name(uuid).active(active).roles(roles).build();
	}
}
