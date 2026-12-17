package dk.digitalidentity.config;

import dk.digitalidentity.security.SecurityUtil;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class SpringSecurityAuditorAware implements AuditorAware<String> {
    @Override
    public Optional<String> getCurrentAuditor() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.of("ukendt");
        }
        if (SecurityUtil.isSystemOrigin()) {
            final Optional<String> apiClientName = SecurityUtil.getApiClient().map(SecurityUtil.ApiClientIdentity::name);
            if (apiClientName.isPresent()) {
                return apiClientName;
            }
        }
        return Optional.of(SecurityUtil.getPrincipalUuid());
    }
}
