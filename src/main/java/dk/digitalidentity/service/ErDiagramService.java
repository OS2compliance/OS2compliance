package dk.digitalidentity.service;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.PluralAttribute;
import jakarta.persistence.metamodel.SingularAttribute;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Immutable;
import org.springframework.stereotype.Service;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Builds a Mermaid ER diagram of the business entities from the JPA metamodel, so the documentation
 * cannot drift from the mapping. Read-only grid views (@Immutable) and abstract base classes are left out.
 */
@Service
public class ErDiagramService {
	private static final int MAX_DEPTH = 3;

	private final EntityManagerFactory entityManagerFactory;
	private volatile ErModel model;

	public List<String> tableNames() {
		return List.copyOf(model().tables().keySet());
	}

	public ErDiagramService(final EntityManagerFactory entityManagerFactory) {
		this.entityManagerFactory = entityManagerFactory;
	}

	/**
	 * @param focus       table or entity name to centre the diagram on, or null/blank for the whole model
	 * @param depth       number of relation hops to include around the focus entity
	 * @param withColumns false gives boxes and lines only, which keeps the full model readable
	 * @return empty if the focus entity does not exist
	 */
	public Optional<String> renderMermaid(final String focus, final int depth, final boolean withColumns) {
		final ErModel current = model();
		if (focus == null || focus.isBlank()) {
			return Optional.of(render(current, current.tables().keySet(), withColumns));
		}
		final String table = current.lookup().get(focus.trim().toLowerCase(Locale.ROOT));
		if (table == null) {
			return Optional.empty();
		}
		final Set<String> included = neighbourhood(current, table, Math.clamp(depth, 0, MAX_DEPTH));
		return Optional.of(render(current, included, withColumns));
	}

	private ErModel model() {
		ErModel result = model;
		if (result == null) {
			synchronized (this) {
				result = model;
				if (result == null) {
					result = buildModel();
					model = result;
				}
			}
		}
		return result;
	}

	private ErModel buildModel() {
		final List<EntityType<?>> entities = entityManagerFactory.getMetamodel().getEntities().stream()
				.filter(ErDiagramService::isBusinessEntity)
				.toList();
		final Map<String, ErTable> tables = new TreeMap<>();
		final Map<String, String> lookup = new HashMap<>();
		final Set<ErRelation> relations = new LinkedHashSet<>();

		for (final EntityType<?> entity : entities) {
			final String tableName = tableName(entity);
			final List<ErColumn> columns = new ArrayList<>();
			for (final Attribute<?, ?> attribute : entity.getAttributes()) {
				addAttribute(tableName, attribute, entities, columns, relations);
			}
			columns.sort(Comparator.comparing((ErColumn column) -> !"PK".equals(column.key())).thenComparing(ErColumn::name));
			tables.put(tableName, new ErTable(tableName, columns));
			lookup.put(tableName.toLowerCase(Locale.ROOT), tableName);
			lookup.put(entity.getName().toLowerCase(Locale.ROOT), tableName);
		}

		final List<ErRelation> knownRelations = relations.stream()
				.filter(relation -> tables.containsKey(relation.from()) && tables.containsKey(relation.to()))
				.toList();
		return new ErModel(tables, knownRelations, lookup);
	}

	private void addAttribute(final String tableName, final Attribute<?, ?> attribute, final List<EntityType<?>> entities,
			final List<ErColumn> columns, final Set<ErRelation> relations) {
		if (attribute instanceof SingularAttribute<?, ?> singular) {
			switch (singular.getPersistentAttributeType()) {
				case BASIC -> {
					// Formulas are computed in SQL and have no column of their own
					if (annotation(attribute, Formula.class) == null) {
						columns.add(new ErColumn(columnName(attribute), typeName(singular.getJavaType()), singular.isId() ? "PK" : ""));
					}
				}
				case MANY_TO_ONE, ONE_TO_ONE -> addReference(tableName, singular, entities, columns, relations);
				default -> {
				}
			}
		} else if (attribute instanceof PluralAttribute<?, ?, ?> plural && plural.getElementType() instanceof EntityType<?> target) {
			final ManyToMany manyToMany = annotation(attribute, ManyToMany.class);
			final OneToMany oneToMany = annotation(attribute, OneToMany.class);
			// Only the owning side is drawn, the inverse side would duplicate the line
			if (manyToMany != null && manyToMany.mappedBy().isBlank()) {
				addRelations(tableName, target, entities, attribute.getName(), "}o--o{", relations);
			} else if (oneToMany != null && oneToMany.mappedBy().isBlank()) {
				addRelations(tableName, target, entities, attribute.getName(), "||--o{", relations);
			}
		}
	}

	private void addReference(final String tableName, final SingularAttribute<?, ?> attribute, final List<EntityType<?>> entities,
			final List<ErColumn> columns, final Set<ErRelation> relations) {
		final OneToOne oneToOne = annotation(attribute, OneToOne.class);
		if (oneToOne != null && !oneToOne.mappedBy().isBlank()) {
			return;
		}
		if (!(attribute.getType() instanceof EntityType<?> target)) {
			return;
		}
		final JoinColumn joinColumn = annotation(attribute, JoinColumn.class);
		final String columnName = joinColumn != null && !joinColumn.name().isBlank()
				? joinColumn.name()
				: toSnakeCase(attribute.getName()) + "_id";
		columns.add(new ErColumn(columnName, idTypeName(target), "FK"));

		final boolean optional = attribute.isOptional() && (joinColumn == null || joinColumn.nullable());
		final String cardinality = oneToOne != null
				? (optional ? "|o--o|" : "|o--||")
				: (optional ? "}o--o|" : "}o--||");
		addRelations(tableName, target, entities, attribute.getName(), cardinality, relations);
	}

	// An abstract target (fx Relatable) has no table, so the line is drawn to each concrete subclass instead
	private void addRelations(final String from, final EntityType<?> target, final List<EntityType<?>> entities,
			final String label, final String cardinality, final Set<ErRelation> relations) {
		for (final EntityType<?> candidate : entities) {
			if (target.getJavaType().isAssignableFrom(candidate.getJavaType())) {
				relations.add(new ErRelation(from, tableName(candidate), label, cardinality));
			}
		}
	}

	private static Set<String> neighbourhood(final ErModel model, final String start, final int depth) {
		final Set<String> visited = new LinkedHashSet<>(List.of(start));
		Set<String> frontier = Set.of(start);
		for (int hop = 0; hop < depth; hop++) {
			final Set<String> next = new LinkedHashSet<>();
			for (final ErRelation relation : model.relations()) {
				if (frontier.contains(relation.from()) && visited.add(relation.to())) {
					next.add(relation.to());
				}
				if (frontier.contains(relation.to()) && visited.add(relation.from())) {
					next.add(relation.from());
				}
			}
			frontier = next;
		}
		return visited;
	}

	private static String render(final ErModel model, final Set<String> included, final boolean withColumns) {
		final StringBuilder diagram = new StringBuilder("erDiagram\n");
		for (final String name : included.stream().sorted().toList()) {
			final ErTable table = model.tables().get(name);
			if (withColumns && !table.columns().isEmpty()) {
				diagram.append("    ").append(name).append(" {\n");
				for (final ErColumn column : table.columns()) {
					diagram.append("        ").append(column.type()).append(' ').append(column.name());
					if (!column.key().isEmpty()) {
						diagram.append(' ').append(column.key());
					}
					diagram.append('\n');
				}
				diagram.append("    }\n");
			} else {
				diagram.append("    ").append(name).append('\n');
			}
		}
		for (final ErRelation relation : model.relations()) {
			if (included.contains(relation.from()) && included.contains(relation.to())) {
				diagram.append("    ").append(relation.from()).append(' ').append(relation.cardinality()).append(' ')
						.append(relation.to()).append(" : \"").append(relation.label()).append("\"\n");
			}
		}
		return diagram.toString();
	}

	private static boolean isBusinessEntity(final EntityType<?> entity) {
		final Class<?> type = entity.getJavaType();
		return !Modifier.isAbstract(type.getModifiers()) && !type.isAnnotationPresent(Immutable.class);
	}

	private static String tableName(final EntityType<?> entity) {
		final Table table = entity.getJavaType().getAnnotation(Table.class);
		if (table != null && !table.name().isBlank()) {
			return table.name();
		}
		return toSnakeCase(entity.getName());
	}

	private static String columnName(final Attribute<?, ?> attribute) {
		final jakarta.persistence.Column column = annotation(attribute, jakarta.persistence.Column.class);
		if (column != null && !column.name().isBlank()) {
			return column.name();
		}
		return toSnakeCase(attribute.getName());
	}

	private static String idTypeName(final EntityType<?> target) {
		return target.hasSingleIdAttribute() ? typeName(target.getIdType().getJavaType()) : "unknown";
	}

	private static String typeName(final Class<?> javaType) {
		if (javaType.isEnum()) {
			return "enum";
		}
		return switch (javaType.getSimpleName()) {
			case "long", "Long" -> "bigint";
			case "int", "Integer" -> "int";
			case "boolean", "Boolean" -> "boolean";
			case "String" -> "string";
			case "LocalDate" -> "date";
			case "LocalDateTime", "OffsetDateTime", "ZonedDateTime", "Instant", "Date", "Timestamp" -> "datetime";
			case "double", "Double", "float", "Float", "BigDecimal" -> "decimal";
			default -> {
				// Mermaid only accepts plain words as attribute types
				final String sanitized = javaType.getSimpleName().replaceAll("[^A-Za-z0-9_]", "").toLowerCase(Locale.ROOT);
				yield sanitized.isEmpty() ? "unknown" : sanitized;
			}
		};
	}

	// Matches Spring Boot's default physical naming strategy, no custom strategy is configured
	private static String toSnakeCase(final String name) {
		return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
	}

	private static <A extends Annotation> A annotation(final Attribute<?, ?> attribute, final Class<A> type) {
		return attribute.getJavaMember() instanceof AnnotatedElement element ? element.getAnnotation(type) : null;
	}

	private record ErColumn(String name, String type, String key) {
	}

	private record ErTable(String name, List<ErColumn> columns) {
	}

	private record ErRelation(String from, String to, String label, String cardinality) {
	}

	private record ErModel(Map<String, ErTable> tables, List<ErRelation> relations, Map<String, String> lookup) {
	}
}
