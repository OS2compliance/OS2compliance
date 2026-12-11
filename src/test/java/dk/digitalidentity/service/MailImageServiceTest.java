package dk.digitalidentity.service;

import dk.digitalidentity.config.OS2complianceConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MailImageServiceTest {
	private static final String KEY = "test/mail-images/3f2b8c1e-5d4a-4e7b-9a10-2c6d8e0f1a23.png";
	private static final String SRC = "/file/img?key=" + KEY;

	@Mock
	private S3Service s3Service;
	private MailImageService service;

	@BeforeEach
	void setUp() {
		final OS2complianceConfiguration configuration = new OS2complianceConfiguration();
		configuration.getS3().setFolderName("test");
		service = new MailImageService(s3Service, configuration);
	}

	@ParameterizedTest
	@ValueSource(strings = {"png", "jpg", "gif"})
	void acceptsAllowedFormats(final String format) throws IOException {
		when(s3Service.upload(anyString(), any(byte[].class))).thenAnswer(invocation -> "test/" + invocation.getArgument(0));

		final String url = service.store(image(format, 400, 100, false));

		assertThat(url).startsWith("/file/img?key=test/mail-images/").endsWith("." + format);
	}

	@Test
	void acceptsTheLargestAllowedSize() throws IOException {
		when(s3Service.upload(anyString(), any(byte[].class))).thenReturn("test/mail-images/x.png");

		assertThat(service.store(image("png", 600, 200, false))).isNotBlank();
	}

	@Test
	void rejectsTooManyBytes() throws IOException {
		assertThatThrownBy(() -> service.store(image("png", 600, 200, true))).hasMessageContaining("50 KB");
		verify(s3Service, never()).upload(anyString(), any(byte[].class));
	}

	@Test
	void rejectsTooManyPixels() throws IOException {
		assertThatThrownBy(() -> service.store(image("png", 601, 200, false))).hasMessageContaining("601 × 200");
		assertThatThrownBy(() -> service.store(image("png", 600, 201, false))).isInstanceOf(MailImageService.MailImageException.class);
		verify(s3Service, never()).upload(anyString(), any(byte[].class));
	}

	@Test
	void rejectsSvgAndFilesThatAreNotImages() {
		assertThatThrownBy(() -> service.store("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes())).hasMessageContaining("PNG");
		assertThatThrownBy(() -> service.store(new byte[2000])).isInstanceOf(MailImageService.MailImageException.class);
		assertThatThrownBy(() -> service.store(new byte[0])).isInstanceOf(MailImageService.MailImageException.class);
	}

	@Test
	void mailWithoutMailImagesIsReturnedUntouched() {
		final String html = "<p>Hej <a href=\"https://example.com/?a=1&b=2\">link</a></p><p><img src=\"https://example.com/x.png\"></p>";

		final MailImageService.MailContent content = service.embedImages(html);

		assertThat(content.html()).isSameAs(html);
		assertThat(content.images()).isEmpty();
		verifyNoInteractions(s3Service);
	}

	@Test
	void imageIsReplacedWithContentIdAndFetchedOnce() throws IOException {
		when(s3Service.downloadBytes(KEY)).thenReturn(image("png", 400, 100, false));

		final MailImageService.MailContent content = service.embedImages(
				"<p><img src=\"" + SRC + "\" alt=\"Logo\"></p><p><img src=\"" + SRC + "\"></p>");

		assertThat(content.images()).hasSize(1);
		final MailImageService.InlineImage image = content.images().getFirst();
		assertThat(image.mimeType()).isEqualTo("image/png");
		assertThat(content.html()).doesNotContain("/file/img").contains("alt=\"Logo\"");
		assertThat(content.html().split("cid:" + image.contentId(), -1)).hasSize(3);
		verify(s3Service, times(1)).downloadBytes(KEY);
	}

	@Test
	void sizeIsWrittenAsAttributes() throws IOException {
		when(s3Service.downloadBytes(KEY)).thenReturn(image("png", 400, 100, false));

		final String natural = service.embedImages("<img src=\"" + SRC + "\" width=\"400\" height=\"100\" style=\"aspect-ratio:400/100;\">").html();
		final String resized = service.embedImages("<img src=\"" + SRC + "\" style=\"width:200px;\">").html();
		final String resizedFigure = service.embedImages("<figure style=\"width:100px;\"><img src=\"" + SRC + "\"></figure>").html();

		assertThat(natural).contains("width=\"400\"").contains("height=\"100\"").doesNotContain("aspect-ratio");
		assertThat(resized).contains("width=\"200\"").contains("height=\"50\"");
		assertThat(resizedFigure).contains("width=\"100\"").contains("height=\"25\"");
	}

	@Test
	void imagesOutsideTheMailImageFolderAreNeverFetched() {
		final MailImageService.MailContent content = service.embedImages("<p>a<img src=\"/file/img?key=test/documents/secret.png\">b</p>");

		assertThat(content.html()).isEqualTo("<p>ab</p>");
		assertThat(content.images()).isEmpty();
		verifyNoInteractions(s3Service);
	}

	@Test
	void imageThatCannotBeReadIsLeftOutAndTheMailIsStillSent() throws IOException {
		when(s3Service.downloadBytes(KEY)).thenReturn(null);

		final MailImageService.MailContent content = service.embedImages("<p>a<img src=\"" + SRC + "\">b</p>");

		assertThat(content.html()).isEqualTo("<p>ab</p>");
		assertThat(content.images()).isEmpty();
	}

	private static byte[] image(final String format, final int width, final int height, final boolean noise) throws IOException {
		final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		final Random random = new Random(1);
		for (int x = 0; x < width; x++) {
			for (int y = 0; y < height; y++) {
				image.setRGB(x, y, noise ? random.nextInt(0xFFFFFF) : 0x3366CC);
			}
		}
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, format, out);
		return out.toByteArray();
	}
}
