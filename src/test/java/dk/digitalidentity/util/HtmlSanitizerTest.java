package dk.digitalidentity.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class HtmlSanitizerTest {

	@Test
	public void removesScriptButKeepsFormattingAndRelativeImages() {
		String html = "<p>Tekst med <strong>fed</strong> og <a href=\"https://example.org\" target=\"_blank\">link</a></p>"
				+ "<figure class=\"image\"><img src=\"/file/img?key=abc\" onerror=\"alert(1)\"></figure>"
				+ "<a href=\"javascript:alert(1)\">farlig</a><script>alert(1)</script>";

		assertThat(new HtmlSanitizer().clean(html)).isEqualTo(
				"<p>Tekst med <strong>fed</strong> og <a href=\"https://example.org\" target=\"_blank\">link</a></p>"
				+ "<figure class=\"image\"><img src=\"/file/img?key=abc\"></figure>"
				+ "<a>farlig</a>");
	}
}
