package dk.digitalidentity.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.validation.constraints.Size;
import lombok.Getter;

import java.util.regex.Pattern;

/**
 * Shared url/name for the link entities. The setters enforce the invariants, so no caller needs to clean
 * the values before saving.
 */
@MappedSuperclass
@Getter
public abstract class AbstractLink {

	// column sizes: url VARCHAR(2048), name VARCHAR(255)
	@Size(max = 2048)
	@Column(nullable = false, length = 2048)
	private String url;

	@Size(max = 255)
	@Column
	private String name;

	private static final Pattern SAFE_SCHEME = Pattern.compile("^(https?://|mailto:)", Pattern.CASE_INSENSITIVE);

	/**
	 * Trims and adds https:// unless the link is http(s) or mailto:, as javascript: and the like run on click. Blank becomes null.
	 * Also used by entities that hold a plain link field instead of extending this class, so the rule exists in one place only.
	 */
	public static String withScheme(final String link) {
		if (link == null || link.isBlank()) {
			return null;
		}
		final String trimmed = link.strip();
		return SAFE_SCHEME.matcher(trimmed).find() ? trimmed : "https://" + trimmed;
	}

	public void setUrl(final String url) {
		this.url = withScheme(url);
	}

	/** Trims the name. A blank name is stored as null. */
	public void setName(final String name) {
		this.name = (name == null || name.isBlank()) ? null : name.trim();
	}
}
