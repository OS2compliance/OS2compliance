package dk.digitalidentity.util;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class HtmlToPlainText {
	private static final String BULLET = "• ";
	private static final String CELL_SEPARATOR = " | ";
	private static final Set<String> BLOCK_TAGS = Set.of(
			"p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "ul", "ol",
			"tr", "table", "blockquote", "pre", "figure", "figcaption", "hr");
	private static final Set<String> CELL_TAGS = Set.of("td", "th");

	private HtmlToPlainText() {
	}

	public static String convert(final String html) {
		if (html == null || html.isBlank()) {
			return null;
		}

		final StringBuilder text = new StringBuilder();
		NodeTraversor.traverse(new NodeVisitor() {
			private int cellDepth = 0;

			@Override
			public void head(final Node node, final int depth) {
				if (node instanceof TextNode textNode) {
					appendText(text, textNode.text().replace(' ', ' '));
				} else if (node instanceof Element element) {
					final String tag = element.normalName();
					if (CELL_TAGS.contains(tag)) {
						if (element.elementSiblingIndex() > 0) {
							text.append(CELL_SEPARATOR);
						}
						cellDepth++;
					} else if ("br".equals(tag) && cellDepth == 0) {
						text.append('\n');
					} else if ("br".equals(tag) || BLOCK_TAGS.contains(tag)) {
						breakLine();
						if ("li".equals(tag)) {
							text.append(BULLET);
						}
					}
				}
			}

			@Override
			public void tail(final Node node, final int depth) {
				if (node instanceof Element element) {
					final String tag = element.normalName();
					if (CELL_TAGS.contains(tag)) {
						cellDepth--;
					} else if (BLOCK_TAGS.contains(tag)) {
						breakLine();
					}
				}
			}

			private void breakLine() {
				if (cellDepth > 0) {
					ensureSpace(text);
				} else {
					ensureNewLine(text);
				}
			}
		}, Jsoup.parseBodyFragment(html).body());

		return collapseBlankLines(text.toString());
	}

	private static void appendText(final StringBuilder text, final String value) {
		final boolean atLineStart = text.isEmpty() || text.charAt(text.length() - 1) == '\n';
		final String toAppend = atLineStart ? value.stripLeading() : value;
		text.append(toAppend);
	}

	private static void ensureNewLine(final StringBuilder text) {
		if (!text.isEmpty() && text.charAt(text.length() - 1) != '\n') {
			text.append('\n');
		}
	}

	private static void ensureSpace(final StringBuilder text) {
		if (!text.isEmpty() && !Character.isWhitespace(text.charAt(text.length() - 1))) {
			text.append(' ');
		}
	}

	private static String collapseBlankLines(final String text) {
		final List<String> lines = new ArrayList<>();
		boolean previousBlank = true;
		for (final String line : text.split("\n")) {
			final String stripped = line.strip().replaceAll(" {2,}", " ");
			if (stripped.isEmpty() || stripped.equals(BULLET.strip())) {
				if (!previousBlank) {
					lines.add("");
				}
				previousBlank = true;
			} else {
				lines.add(stripped);
				previousBlank = false;
			}
		}

		while (!lines.isEmpty() && lines.getLast().isEmpty()) {
			lines.removeLast();
		}

		return lines.isEmpty() ? null : String.join("\n", lines);
	}
}
