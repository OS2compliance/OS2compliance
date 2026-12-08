package dk.digitalidentity.security;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.service.ApiClientService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Slf4j
public class ApiSecurityFilter implements Filter {
    private static final List<String> READ_METHODS = List.of("GET", "HEAD", "OPTIONS");
    private final ApiClientService apiClientService;

    public ApiSecurityFilter(final ApiClientService apiClientService) {
        this.apiClientService = apiClientService;
    }

    @Override
    public void doFilter(final ServletRequest servletRequest, final ServletResponse servletResponse, final FilterChain filterChain) throws IOException, ServletException {
        final HttpServletRequest request = (HttpServletRequest) servletRequest;
        final HttpServletResponse response = (HttpServletResponse) servletResponse;
        // we are using a custom header instead of Authorization because the Authorization header plays very badly with the SAML filter
        final String authHeader = request.getHeader("ApiKey");
        if (authHeader != null) {
            final Optional<ApiClient> client = apiClientService.getClientByApiKey(authHeader);
            if (client.isPresent()) {
                if (client.get().isReadOnly() && !READ_METHODS.contains(request.getMethod())) {
                    log.warn("Read-only api client {} attempted {} {}", client.get().getName(), request.getMethod(), request.getRequestURI());
                    response.sendError(403, "ApiKey is read-only");
                    return;
                }
                SecurityUtil.loginSystemUser(List.of(new SamlGrantedAuthority(Roles.AUTHENTICATED)), client.get().getName());
                filterChain.doFilter(servletRequest, servletResponse);
                return;
            }
        }
        unauthorized(request, response, authHeader != null);
    }

    private static void unauthorized(final HttpServletRequest request, final HttpServletResponse response, final boolean headerPresent) throws IOException {
        log.warn("{} ApiKey on {} from {}", headerPresent ? "Unknown" : "Missing", request.getRequestURI(), request.getRemoteAddr());
        response.sendError(401, "Invalid ApiKey header");
    }
}
