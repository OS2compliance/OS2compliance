package dk.digitalidentity.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

/**
 * Shared url/name for the link entities. The setters enforce the invariants, so no caller needs to clean
 * the values before saving.
 */
@MappedSuperclass
@Getter
public abstract class AbstractLink {

	@Column(nullable = false)
	private String url;

	@Column
	private String name;

	/**
	 * Adds https:// if the link has no scheme. An empty link becomes null. Also used by entities that hold a plain
	 * link field instead of extending this class, so the rule exists in one place only.
	 */
	public static String withScheme(final String link) {
		if (link == null || link.isEmpty()) {
			return null;
		}
		return link.contains("://") ? link : "https://" + link;
	}

	public void setUrl(final String url) {
		this.url = withScheme(url);
	}

	/** Trims the name. A blank name is stored as null. */
	public void setName(final String name) {
		this.name = (name == null || name.isBlank()) ? null : name.trim();
	}
}
