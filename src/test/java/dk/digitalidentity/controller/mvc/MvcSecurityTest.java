package dk.digitalidentity.controller.mvc;


import dk.digitalidentity.TestContainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;

/**
 * This class checks that no controller allows unauthenticated requests.
 * It does not test all endpoints but, so it is expected authentication annotations are placed on the controller classes.
 */
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestContainersConfiguration.class)
@ActiveProfiles({"test"})
@TestPropertySource("/application-test.properties")
public class MvcSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    public void failsWhenUnauthenticated() throws Exception {
        assertUrlProtected("/dashboard");
        assertUrlProtected("/assets");
        assertUrlProtected("/contacts");
        assertUrlProtected("/documents");
        assertUrlProtected("/registers");
        assertUrlProtected("/relatables");
        assertUrlProtected("/reports");
        assertUrlProtected("/risks");
        assertUrlProtected("/settings");
        assertUrlProtected("/standards");
        assertUrlProtected("/suppliers");
        assertUrlProtected("/tasks");
		assertUrlProtected("/developer/datamodel");
    }

    private void assertUrlProtected(final String url) throws Exception {
        mockMvc.perform(get(url))
            .andExpect(status().is3xxRedirection())
			.andExpect(header().string("Location",
						anyOf(
								is("http://localhost/login"),
								is("http://localhost/saml2/authenticate?registrationId=IdP")
						)));
    }

}
