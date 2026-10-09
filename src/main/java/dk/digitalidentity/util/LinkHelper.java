package dk.digitalidentity.util;

import org.springframework.util.StringUtils;

public class LinkHelper {

    /**
     * Add https:// if the link doesn't have a schema
     */
    public static String linkify(final String link) {
        if (link == null || link.isEmpty()) {
            return null;
        }
        if (!link.contains("://")) {
            return "https://" + link;
        }
        return link;
    }

    /**
     * Trim the link name, returning null if it is blank
     */
    public static String normalizeName(final String name) {
        return StringUtils.hasText(name) ? name.trim() : null;
    }

}
