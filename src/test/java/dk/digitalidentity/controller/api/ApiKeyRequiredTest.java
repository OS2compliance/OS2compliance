package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.service.ApiClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Finds every endpoint under /api/ and checks that none of them can be reached without a valid api key,
 * so new resources are covered without having to be listed here.
 */
@AutoConfigureMockMvc
public class ApiKeyRequiredTest extends BaseIntegrationTest {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping handlerMapping;
	@MockitoBean
	private ApiClientService apiClientService;

	@BeforeEach
	public void setup() {
		doReturn(Optional.empty()).when(apiClientService).getClientByApiKey(anyString());
	}

	@Test
	public void everyApiEndpointRequiresAnApiKey() throws Exception {
		final Set<String> endpoints = apiEndpoints();
		// Guards against the discovery silently finding nothing
		assertFalse(endpoints.isEmpty());
		assertTrue(endpoints.contains("GET /api/v1/assets"));

		final List<String> failures = new ArrayList<>();
		for (final String endpoint : endpoints) {
			final String[] parts = endpoint.split(" ");
			final HttpMethod method = HttpMethod.valueOf(parts[0]);
			if (statusOf(method, parts[1], null) != 401) {
				failures.add(endpoint + " is reachable without an api key");
			}
			if (statusOf(method, parts[1], "unknown-key") != 401) {
				failures.add(endpoint + " is reachable with an unknown api key");
			}
		}
		assertTrue(failures.isEmpty(), String.join("\n", failures));
	}

	private int statusOf(final HttpMethod method, final String url, final String apiKey) throws Exception {
		final var builder = request(method, url).contentType(MediaType.APPLICATION_JSON).content("{ }");
		if (apiKey != null) {
			builder.header("ApiKey", apiKey);
		}
		return mockMvc.perform(builder).andReturn().getResponse().getStatus();
	}

	private Set<String> apiEndpoints() {
		final Set<String> endpoints = new LinkedHashSet<>();
		for (final RequestMappingInfo info : handlerMapping.getHandlerMethods().keySet()) {
			if (info.getPathPatternsCondition() == null) {
				continue;
			}
			final Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
			for (final String pattern : info.getPathPatternsCondition().getPatternValues()) {
				if (!pattern.startsWith("/api/")) {
					continue;
				}
				// Path variables get a dummy value, the api key is checked before the controller is reached
				final String url = pattern.replaceAll("\\{[^}]*}", "1");
				if (methods.isEmpty()) {
					endpoints.add("GET " + url);
				}
				methods.forEach(method -> endpoints.add(method.name() + " " + url));
			}
		}
		return endpoints;
	}
}
