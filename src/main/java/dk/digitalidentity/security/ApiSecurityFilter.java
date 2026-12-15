package dk.digitalidentity.security;

import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.samlmodule.model.SamlGrantedAuthority;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.UserService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Slf4j
public class ApiSecurityFilter implements Filter {
    private static final List<String> READ_METHODS = List.of("GET", "HEAD", "OPTIONS");
    private static final String ON_BEHALF_OF_HEADER = "On-Behalf-Of";
    private final ApiClientService apiClientService;
    private final UserService userService;

    public ApiSecurityFilter(final ApiClientService apiClientService, final UserService userService) {
        this.apiClientService = apiClientService;
        this.userService = userService;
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
                if (client.get().isBlocked()) {
                    log.warn("Blocked api client {} attempted {} {}", client.get().getName(), request.getMethod(), request.getRequestURI());
                    response.sendError(403, "ApiKey is blocked");
                    return;
                }
                if (client.get().isReadOnly() && !READ_METHODS.contains(request.getMethod())) {
                    log.warn("Read-only api client {} attempted {} {}", client.get().getName(), request.getMethod(), request.getRequestURI());
                    response.sendError(403, "ApiKey is read-only");
                    return;
                }
                final String onBehalfOf = request.getHeader(ON_BEHALF_OF_HEADER);
                final boolean actsOnBehalf = StringUtils.hasText(onBehalfOf);
                final Optional<User> user = actsOnBehalf ? userService.findByUserId(onBehalfOf.strip()) : Optional.empty();
                // A read records nothing, so it need not fail for someone who has no account here.
                if (actsOnBehalf && user.isEmpty() && !READ_METHODS.contains(request.getMethod())) {
                    log.warn("Api client {} attempted {} {} on behalf of a user who is not active", client.get().getName(), request.getMethod(), request.getRequestURI());
                    response.sendError(403, "On-Behalf-Of is not an active user");
                    return;
                }
                if (user.isPresent()) {
                    SecurityUtil.loginApiUserOnBehalfOf(user.get(), client.get());
                } else {
                    SecurityUtil.loginSystemUser(List.of(new SamlGrantedAuthority(Roles.AUTHENTICATED)), client.get());
                }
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
