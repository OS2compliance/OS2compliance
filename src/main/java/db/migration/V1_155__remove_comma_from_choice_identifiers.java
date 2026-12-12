package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// These lists' identifiers are bound and stored as comma separated sets, so a comma from the caption split the identifier.
public class V1_155__remove_comma_from_choice_identifiers extends BaseJavaMigration {
	private static final String LISTS = "'dp-access-who-list', 'dp-person-storage-duration-list', 'dp-person-categories-list', 'dp-person-categories-sensitive-list', 'dp-categories-list'";
	private static final List<String[]> SET_COLUMNS = List.of(
			new String[] { "data_processing", "access_who_identifiers" },
			new String[] { "data_processing", "storage_time_identifier" },
			new String[] { "data_processing_categories_registered", "person_cat_info_identifiers" },
			new String[] { "tia", "information_types" },
			new String[] { "tia", "registered_categories" });

	@Override
	public void migrate(Context context) throws SQLException {
		Connection connection = context.getConnection();
		Map<Long, String> ids = new LinkedHashMap<>();
		Map<String, String> renames = new LinkedHashMap<>();
		try (Statement statement = connection.createStatement();
		     ResultSet rs = statement.executeQuery("""
				     SELECT DISTINCT cv.id, cv.identifier
				     FROM choice_values cv
				     JOIN choice_list_values clv ON clv.choice_value_id = cv.id
				     JOIN choice_lists cl ON cl.id = clv.choice_list_id
				     WHERE cl.identifier IN (%s)
				       AND cv.identifier LIKE '%%,%%'
				       AND NOT EXISTS (SELECT 1 FROM choice_values x WHERE x.identifier = REPLACE(cv.identifier, ',', ''))
				     """.formatted(LISTS))) {
			while (rs.next()) {
				String oldIdentifier = rs.getString(2);
				String newIdentifier = oldIdentifier.replace(",", "");
				if (!renames.containsValue(newIdentifier)) {
					ids.put(rs.getLong(1), newIdentifier);
					renames.put(oldIdentifier, newIdentifier);
				}
			}
		}
		if (renames.isEmpty()) {
			return;
		}

		try (PreparedStatement update = connection.prepareStatement("UPDATE choice_values SET identifier = ? WHERE id = ?")) {
			for (Map.Entry<Long, String> id : ids.entrySet()) {
				update.setString(1, id.getValue());
				update.setLong(2, id.getKey());
				update.executeUpdate();
			}
		}

		try (PreparedStatement update = connection.prepareStatement(
				"UPDATE data_processing_categories_registered SET person_categories_registered_identifier = ? WHERE person_categories_registered_identifier = ?")) {
			for (Map.Entry<String, String> rename : renames.entrySet()) {
				update.setString(1, rename.getValue());
				update.setString(2, rename.getKey());
				update.executeUpdate();
			}
		}

		for (String[] column : SET_COLUMNS) {
			repairColumn(connection, column[0], column[1], renames);
		}
	}

	private static void repairColumn(Connection connection, String table, String column, Map<String, String> renames) throws SQLException {
		Map<Long, String> repaired = new LinkedHashMap<>();
		try (Statement statement = connection.createStatement();
		     ResultSet rs = statement.executeQuery("SELECT id, " + column + " FROM " + table + " WHERE " + column + " LIKE '%,%'")) {
			while (rs.next()) {
				String joined = rs.getString(2);
				String result = repair(joined, renames);
				if (!result.equals(joined)) {
					repaired.put(rs.getLong(1), result);
				}
			}
		}

		try (PreparedStatement update = connection.prepareStatement("UPDATE " + table + " SET " + column + " = ? WHERE id = ?")) {
			for (Map.Entry<Long, String> row : repaired.entrySet()) {
				update.setString(1, row.getValue());
				update.setLong(2, row.getKey());
				update.executeUpdate();
			}
		}
	}

	// Form binding split a single selected identifier into trimmed parts, stored in any order.
	static String repair(String joined, Map<String, String> renames) {
		Set<String> elements = new LinkedHashSet<>(Arrays.stream(joined.split(",")).map(String::trim).toList());
		Set<String> matchedParts = new HashSet<>();
		Set<String> added = new LinkedHashSet<>();
		for (Map.Entry<String, String> rename : renames.entrySet()) {
			List<String> parts = Arrays.stream(rename.getKey().split(",")).map(String::trim).toList();
			if (elements.containsAll(parts)) {
				matchedParts.addAll(parts);
				added.add(rename.getValue());
			}
		}
		if (added.isEmpty()) {
			return joined;
		}

		elements.removeAll(matchedParts);
		elements.addAll(added);
		return String.join(",", elements);
	}
}
