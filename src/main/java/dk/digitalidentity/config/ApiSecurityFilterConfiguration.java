package dk.digitalidentity.config;

import dk.digitalidentity.security.ApiSecurityFilter;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.UserService;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApiSecurityFilterConfiguration {
    private final ApiClientService apiClientService;
    private final UserService userService;

    public ApiSecurityFilterConfiguration(final ApiClientService apiClientService, final UserService userService) {
        this.apiClientService = apiClientService;
        this.userService = userService;
    }

    @Bean
    public FilterRegistrationBean<ApiSecurityFilter> apiSecurityFilter() {
        final ApiSecurityFilter filter = new ApiSecurityFilter(apiClientService, userService);
        final FilterRegistrationBean<ApiSecurityFilter> filterRegistrationBean = new FilterRegistrationBean<>(filter);
        filterRegistrationBean.addUrlPatterns("/api/*");
        filterRegistrationBean.setOrder(100);
        return filterRegistrationBean;
    }
}
