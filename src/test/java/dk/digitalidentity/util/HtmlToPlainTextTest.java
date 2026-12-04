package dk.digitalidentity.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HtmlToPlainTextTest {

	@Test
	void nullAndBlankGiveNull() {
		assertNull(HtmlToPlainText.convert(null));
		assertNull(HtmlToPlainText.convert(""));
		assertNull(HtmlToPlainText.convert("   "));
		assertNull(HtmlToPlainText.convert("<p>&nbsp;</p><p><br></p>"));
	}

	@Test
	void paragraphsBecomeLines() {
		assertEquals("Første\nAnden", HtmlToPlainText.convert("<p>Første</p>\n<p>Anden</p>"));
	}

	@Test
	void inlineFormattingIsDroppedButSpacingKept() {
		assertEquals("Fed og kursiv med link",
				HtmlToPlainText.convert("<p><strong>Fed</strong> og <em>kursiv</em> med <a href=\"https://example.com\">link</a></p>"));
	}

	@Test
	void breaksBecomeLineBreaks() {
		assertEquals("Linje 1\nLinje 2", HtmlToPlainText.convert("<p>Linje 1<br>Linje 2</p>"));
	}

	@Test
	void listItemsGetBullets() {
		assertEquals("Intro\n• Et\n• To\nSlut",
				HtmlToPlainText.convert("<p>Intro</p><ul><li>Et</li><li>To</li></ul><p>Slut</p>"));
	}

	@Test
	void emptyParagraphsAreDropped() {
		assertEquals("A\nB", HtmlToPlainText.convert("<p>A</p><p>&nbsp;</p><p>&nbsp;</p><p>B</p>"));
	}

	@Test
	void repeatedBreaksCollapseToOneBlankLine() {
		assertEquals("A\n\nB", HtmlToPlainText.convert("<p>A<br><br><br>B</p>"));
	}

	@Test
	void tableRowsBecomeLinesWithSeparatedCells() {
		assertEquals("Intro\nNavn | Rolle\nAnna | Support\nBo | Drift Backup\nSlut",
				HtmlToPlainText.convert("<p>Intro</p><figure class=\"table\"><table>"
						+ "<thead><tr><th>Navn</th><th>Rolle</th></tr></thead>"
						+ "<tbody><tr><td>Anna</td><td>Support</td></tr>"
						+ "<tr><td>Bo</td><td><p>Drift</p><p>Backup</p></td></tr></tbody>"
						+ "</table></figure><p>Slut</p>"));
	}

	@Test
	void listsAndBreaksInsideCellsStayOnTheRow() {
		assertEquals("A | • Et • To | C D",
				HtmlToPlainText.convert("<table><tr><td>A</td><td><ul><li>Et</li><li>To</li></ul></td><td>C<br>D</td></tr></table>"));
	}

	@Test
	void emptyCellsKeepTheirPlace() {
		assertEquals("A | | C", HtmlToPlainText.convert("<table><tr><td>A</td><td></td><td>C</td></tr></table>"));
	}

	@Test
	void entitiesAreDecoded() {
		assertEquals("Æ & Ø < Å", HtmlToPlainText.convert("<p>&AElig; &amp; &Oslash; &lt; &Aring;</p>"));
	}

	@Test
	void plainTextIsReturnedAsIs() {
		assertEquals("Bare tekst", HtmlToPlainText.convert("Bare tekst"));
	}
}
