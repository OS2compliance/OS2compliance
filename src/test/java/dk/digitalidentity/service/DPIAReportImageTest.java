package dk.digitalidentity.service;

import com.sun.net.httpserver.HttpServer;
import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.DPIATemplateQuestion;
import dk.digitalidentity.model.entity.DPIATemplateSection;
import jakarta.persistence.EntityManager;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class DPIAReportImageTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private DPIAService dpiaService;
    @Autowired private AssetService assetService;
    @MockitoBean private S3Service s3Service;

    @Test
    public void reportEmbedsUploadedImagesAndFetchesNoOtherUrl() throws Exception {
        final AtomicInteger requests = new AtomicInteger();
        final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            when(s3Service.downloadBytes("billede.png")).thenReturn(png());
            final DPIA dpia = dpiaService.create(List.of(), "Konsekvensanalyse med billeder", null, null, null);
            final DPIATemplateQuestion question = templateQuestion();
            final String answer = "<p><img src=\\\"/file/img?key=billede.png\\\"><img src=\\\"http://127.0.0.1:%d/intern\\\"></p>"
                    .formatted(server.getAddress().getPort());

            mockMvc.perform(put("/rest/dpia/{id}/response/setfield", dpia.getId()).with(csrf().asHeader())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id\": %d, \"fieldName\": \"response\", \"value\": \"%s\"}".formatted(question.getId(), answer)))
                    .andExpect(status().isOk());

            try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(assetService.getDPIADocx(dpia).toByteArray()))) {
                assertThat(docx.getAllPictures()).hasSize(1);
            }
            assertThat(requests).hasValue(0);
        }
        finally {
            server.stop(0);
        }
    }

    private DPIATemplateQuestion templateQuestion() {
        final DPIATemplateSection section = new DPIATemplateSection();
        section.setSortKey(1L);
        section.setIdentifier("billeder");
        section.setHeading("Billeder");
        final DPIATemplateQuestion question = new DPIATemplateQuestion();
        question.setSortKey(1L);
        question.setQuestion("Vedhæft billeder");
        question.setDpiaTemplateSection(section);
        section.getDpiaTemplateQuestions().add(question);
        entityManager.persist(section);
        return question;
    }

    private static byte[] png() throws Exception {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
