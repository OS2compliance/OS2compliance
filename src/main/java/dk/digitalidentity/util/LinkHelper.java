package dk.digitalidentity.util;

import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

// Bean so templates can call @linkHelper.linkify on links already stored without a safe scheme
@Component
public class LinkHelper {
    private static final Pattern SAFE_SCHEME = Pattern.compile("^(https?://|mailto:)", Pattern.CASE_INSENSITIVE);

    /** Other schemes, e.g. javascript:, would run on click, so they get https:// in front */
    public static String linkify(final String link) {
        if (link == null || link.isBlank()) {
            return null;
        }
        final String trimmed = link.strip();
        if (SAFE_SCHEME.matcher(trimmed).find()) {
            return trimmed;
        }
        return "https://" + trimmed;
    }

}
