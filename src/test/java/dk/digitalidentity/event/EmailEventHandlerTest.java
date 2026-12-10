package dk.digitalidentity.event;

import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.service.MailImageService;
import dk.digitalidentity.service.MailLogService;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class EmailEventHandlerTest {
	@Mock
	private OS2complianceConfiguration configuration;
	@Mock
	private MailLogService mailLogService;
	@Mock
	private MailImageService mailImageService;
	@InjectMocks
	private EmailEventHandler handler;

	@Test
	void mailWithoutImagesKeepsTheOldStructure() throws Exception {
		final Multipart multipart = handler.buildContent(new MailImageService.MailContent("<p>Hej</p>", List.of()), List.of());

		assertThat(multipart.getContentType()).startsWith("multipart/mixed");
		assertThat(multipart.getCount()).isEqualTo(1);
		assertThat(multipart.getBodyPart(0).getDataHandler().getContentType()).startsWith("text/html");
	}

	@Test
	void imagesAreSentAsInlinePartsInARelatedMultipart() throws Exception {
		final MailImageService.InlineImage image = new MailImageService.InlineImage("logo@os2compliance", "image/png", new byte[]{1, 2, 3}, "billede.png");
		final MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
		message.setContent(handler.buildContent(new MailImageService.MailContent("<p><img src=\"cid:logo@os2compliance\"></p>", List.of(image)), List.of()));

		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		message.writeTo(out);
		final String raw = out.toString(StandardCharsets.UTF_8);

		assertThat(raw).contains("multipart/related")
				.contains("Content-ID: <logo@os2compliance>")
				.contains("Content-Disposition: inline")
				.doesNotContain("Content-Disposition: attachment");
		assertThat(raw.indexOf("multipart/mixed")).isLessThan(raw.indexOf("multipart/related"));
	}
}
