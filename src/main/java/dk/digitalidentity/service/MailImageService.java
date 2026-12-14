package dk.digitalidentity.service;

import dk.digitalidentity.config.OS2complianceConfiguration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailImageService {
	public static final int MAX_BYTES = 50 * 1024;
	public static final int MAX_WIDTH = 600;
	public static final int MAX_HEIGHT = 200;
	public static final String TOO_MANY_BYTES_MESSAGE = "Billedet er for stort. Højst " + (MAX_BYTES / 1024) + " KB er tilladt, fordi billedet følger med i hver enkelt mail.";

	private static final String IMAGE_URL_PREFIX = "/file/img?key=";
	public static final Map<String, Object> EDITOR_SETTINGS = Map.of("maxBytes", MAX_BYTES, "maxWidth", MAX_WIDTH, "maxHeight", MAX_HEIGHT, "tooManyBytesMessage", TOO_MANY_BYTES_MESSAGE, "urlPrefix", IMAGE_URL_PREFIX);
	private static final String KEY_FOLDER = "mail-images/";
	private static final Map<String, String> MIME_TYPES = Map.of("png", "image/png", "jpeg", "image/jpeg", "gif", "image/gif");
	private static final Map<String, String> EXTENSIONS = Map.of("image/png", "png", "image/jpeg", "jpg", "image/gif", "gif");
	private static final Pattern CSS_PX_WIDTH = Pattern.compile("(?<![\\w-])width\\s*:\\s*(\\d+(?:\\.\\d+)?)px", Pattern.CASE_INSENSITIVE);
	private static final Pattern PX_ATTRIBUTE = Pattern.compile("(\\d+(?:\\.\\d+)?)(?:px)?");
	private static final Pattern SIZE_DECLARATION = Pattern.compile("(?<![\\w-])(?:width|height|aspect-ratio)\\s*:[^;]*;?", Pattern.CASE_INSENSITIVE);
	// Exactly what store() generates, so a key can neither leave the folder nor point at another file in it
	private static final Pattern STORED_FILE_NAME = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(?:png|jpg|gif)");

	private final S3Service s3Service;
	private final OS2complianceConfiguration configuration;

	public record InlineImage(String contentId, String mimeType, byte[] data, String fileName) {}

	public record MailContent(String html, List<InlineImage> images) {}

	public static class MailImageException extends RuntimeException {
		public MailImageException(final String message) {
			super(message);
		}
	}

	private record ImageInfo(String mimeType, int width, int height) {}

	private record LoadedImage(InlineImage image, int width, int height) {}

	/**
	 * Validates an uploaded mail image and stores it in the file archive.
	 *
	 * @return the relative url the editor puts in the template
	 */
	public String store(final byte[] data) {
		if (data == null || data.length == 0) {
			throw new MailImageException("Der blev ikke modtaget nogen fil.");
		}
		if (data.length > MAX_BYTES) {
			throw new MailImageException(TOO_MANY_BYTES_MESSAGE);
		}

		// The format comes from the file content, not from the file name or the content type sent by the browser
		final ImageInfo info = inspect(data);
		if (info == null) {
			throw new MailImageException("Billedet skal være en PNG-, JPG- eller GIF-fil.");
		}
		if (info.width() > MAX_WIDTH || info.height() > MAX_HEIGHT) {
			throw new MailImageException("Billedet er for stort. Højst " + MAX_WIDTH + " × " + MAX_HEIGHT + " pixel er tilladt (billedet er " + info.width() + " × " + info.height() + ").");
		}

		final String key = s3Service.upload(KEY_FOLDER + UUID.randomUUID() + "." + EXTENSIONS.get(info.mimeType()), data);
		return IMAGE_URL_PREFIX + key;
	}

	/**
	 * Replaces images from the mail image folder with references to inline parts. Mails without such images are returned exactly as they came in.
	 */
	public MailContent embedImages(final String html) {
		if (html == null || !html.contains(IMAGE_URL_PREFIX)) {
			return new MailContent(html, List.of());
		}

		final Document document = Jsoup.parseBodyFragment(html);
		document.outputSettings().prettyPrint(false);

		// One fetch per image, even if it is used more than once
		final Map<String, Optional<LoadedImage>> loadedByKey = new HashMap<>();
		for (final Element img : document.select("img[src^=\"" + IMAGE_URL_PREFIX + "\"]")) {
			final String key = img.attr("src").substring(IMAGE_URL_PREFIX.length());
			final Optional<LoadedImage> loaded = loadedByKey.computeIfAbsent(key, this::load);
			if (loaded.isEmpty()) {
				img.remove();
				continue;
			}
			img.attr("src", "cid:" + loaded.get().image().contentId());
			applySize(img, loaded.get().width(), loaded.get().height());
		}

		final List<InlineImage> images = loadedByKey.values().stream()
				.flatMap(Optional::stream)
				.map(LoadedImage::image)
				.toList();
		return new MailContent(document.body().html(), images);
	}

	// Only images uploaded through the mail template editor are embedded; the mail never fetches any other url or file
	private Optional<LoadedImage> load(final String key) {
		final String folder = configuration.getS3().getFolderName() + "/" + KEY_FOLDER;
		if (!key.startsWith(folder) || !STORED_FILE_NAME.matcher(key.substring(folder.length())).matches()) {
			log.warn("Image in mail is not a mail image and is left out: {}", key);
			return Optional.empty();
		}

		try {
			final byte[] data = s3Service.downloadBytes(key);
			final ImageInfo info = data == null ? null : inspect(data);
			if (info == null) {
				log.warn("Image in mail could not be read and is left out: {}", key);
				return Optional.empty();
			}

			final InlineImage image = new InlineImage(UUID.randomUUID() + "@os2compliance", info.mimeType(), data, "billede." + EXTENSIONS.get(info.mimeType()));
			return Optional.of(new LoadedImage(image, info.width(), info.height()));
		}
		catch (final IOException | RuntimeException e) {
			log.warn("Image in mail could not be fetched and is left out: {}", key, e);
			return Optional.empty();
		}
	}

	// Outlook ignores CSS sizes and scales by screen DPI, so the size must be attributes. The CSS is kept in step for the other mail clients.
	private static void applySize(final Element img, final int naturalWidth, final int naturalHeight) {
		// The image is never shown larger than the file itself, so the upload limit also caps the size however far it is dragged in the editor
		final int width = (int) Math.max(1, Math.min(Math.round(requestedWidth(img, naturalWidth)), naturalWidth));
		final int height = (int) Math.max(1, Math.round((double) width * naturalHeight / naturalWidth));

		img.attr("width", String.valueOf(width));
		img.attr("height", String.valueOf(height));
		final String remainingStyle = SIZE_DECLARATION.matcher(img.attr("style")).replaceAll("").strip();
		img.attr("style", (remainingStyle + " width:" + width + "px; height:" + height + "px;").strip());
	}

	// The editor stores a resize as CSS on the image or on its figure; the width attribute is the original size
	private static double requestedWidth(final Element img, final int naturalWidth) {
		Double width = cssPxWidth(img.attr("style"));
		if (width == null && img.parent() != null && img.parent().is("figure")) {
			width = cssPxWidth(img.parent().attr("style"));
		}
		if (width == null) {
			final Matcher attribute = PX_ATTRIBUTE.matcher(img.attr("width").strip());
			width = attribute.matches() ? Double.valueOf(attribute.group(1)) : null;
		}
		return width != null ? width : naturalWidth;
	}

	private static Double cssPxWidth(final String style) {
		final Matcher matcher = CSS_PX_WIDTH.matcher(style);
		return matcher.find() ? Double.valueOf(matcher.group(1)) : null;
	}

	// Reads format and size from the header only, so the pixels are never decoded
	private static ImageInfo inspect(final byte[] data) {
		try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
			final Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) {
				return null;
			}

			final ImageReader reader = readers.next();
			try {
				reader.setInput(in);
				final String mimeType = MIME_TYPES.get(reader.getFormatName().toLowerCase(Locale.ROOT));
				return mimeType == null ? null : new ImageInfo(mimeType, reader.getWidth(0), reader.getHeight(0));
			}
			finally {
				reader.dispose();
			}
		}
		catch (final IOException | RuntimeException e) {
			return null;
		}
	}
}
