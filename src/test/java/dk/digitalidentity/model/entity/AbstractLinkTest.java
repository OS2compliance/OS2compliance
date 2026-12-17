package dk.digitalidentity.model.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class AbstractLinkTest {

    @Test
    public void onlyHttpAndMailtoStayClickableAsIs() {
        assertThat(AbstractLink.withScheme("https://example.dk/a")).isEqualTo("https://example.dk/a");
        assertThat(AbstractLink.withScheme("mailto:a@example.dk")).isEqualTo("mailto:a@example.dk");
        assertThat(AbstractLink.withScheme("javascript://%0aalert(1)")).isEqualTo("https://javascript://%0aalert(1)");
    }
}
