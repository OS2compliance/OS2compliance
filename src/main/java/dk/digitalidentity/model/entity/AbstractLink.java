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

	/** Adds https:// if the url has no scheme. An empty url is stored as null. */
	public void setUrl(final String url) {
		if (url == null || url.isEmpty()) {
			this.url = null;
		}
		else if (!url.contains("://")) {
			this.url = "https://" + url;
		}
		else {
			this.url = url;
		}
	}

	/** Trims the name. A blank name is stored as null. */
	public void setName(final String name) {
		this.name = (name == null || name.isBlank()) ? null : name.trim();
	}
}
