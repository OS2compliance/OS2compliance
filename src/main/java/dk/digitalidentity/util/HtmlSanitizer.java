package dk.digitalidentity.util;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

@Component
public class HtmlSanitizer {
	// Bruges kun til at godkende protokollen på relative links som /file/img?key=..., der bevares relative
	private static final String BASE_URI = "https://localhost/";

	// Ud over relaxed: det CKEditor skriver for billeder, tabelegenskaber og link-dekoratorer
	private static final Safelist SAFELIST = Safelist.relaxed()
			.addTags("figure", "figcaption", "hr", "s")
			.addAttributes(":all", "class", "style")
			.addAttributes("a", "target", "rel", "download")
			.removeProtocols("a", "href", "ftp")
			.addProtocols("img", "src", "data")
			.preserveRelativeLinks(true);

	public String clean(final String html) {
		if (html == null) {
			return null;
		}
		return Jsoup.clean(html, BASE_URI, SAFELIST, new Document.OutputSettings().prettyPrint(false));
	}
}
