package dk.digitalidentity.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class LinkHelperTest {

    @Test
    public void onlyHttpAndMailtoStayClickableAsIs() {
        assertThat(LinkHelper.linkify("https://example.dk/a")).isEqualTo("https://example.dk/a");
        assertThat(LinkHelper.linkify("mailto:a@example.dk")).isEqualTo("mailto:a@example.dk");
        assertThat(LinkHelper.linkify("javascript://%0aalert(1)")).isEqualTo("https://javascript://%0aalert(1)");
    }
}
