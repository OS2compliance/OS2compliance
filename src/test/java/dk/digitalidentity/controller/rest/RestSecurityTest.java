package dk.digitalidentity.controller.rest;

import dk.digitalidentity.TestContainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestContainersConfiguration.class)
@ActiveProfiles({"test"})
@TestPropertySource("/application-test.properties")
public class RestSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    public void failsWhenUnauthenticated() throws Exception {
        assertUrlProtected("/rest/assets");
        assertUrlProtected("/rest/choice-lists");
        assertUrlProtected("/rest/cvr");
        assertUrlProtected("/rest/documents");
        assertUrlProtected("/rest/kitos");
        assertUrlProtected("/rest/measures");
        assertUrlProtected("/rest/ous");
        assertUrlProtected("/rest/registers");
        assertUrlProtected("/rest/relatable");
        assertUrlProtected("/rest/risks");
        assertUrlProtected("/rest/standards");
        assertUrlProtected("/rest/suppliers");
        assertUrlProtected("/rest/tasks");
        assertUrlProtected("/rest/users");
		assertUrlProtected("/rest/admin/developer/datamodel/entities");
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
