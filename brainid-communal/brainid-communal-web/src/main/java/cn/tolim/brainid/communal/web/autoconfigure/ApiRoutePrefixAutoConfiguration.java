package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ApiRoutePrefixAutoConfiguration {

    private static final Set<String> ALLOWED_EXACT_PATHS = Set.of(
            "/",
            "/error",
            "/favicon.ico",
            "/metadata/version",
            "/swagger-ui.html");
    private static final List<String> ALLOWED_PATH_PREFIXES = List.of(
            "/actuator",
            "/swagger-ui/",
            "/v3/api-docs",
            "/static/",
            "/exception/",
            "/webjars/");

    @Bean
    FilterRegistrationBean<ApiRoutePrefixFilter> apiRoutePrefixFilter() {
        FilterRegistrationBean<ApiRoutePrefixFilter> registration =
                new FilterRegistrationBean<>(new ApiRoutePrefixFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }

    static final class ApiRoutePrefixFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain filterChain)
                throws ServletException, IOException {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            if (isApiPath(path) || isExemptPath(path)) {
                filterChain.doFilter(request, response);
                return;
            }
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }

        private static boolean isApiPath(String path) {
            return path.equals(ApiVersion.PREFIX)
                    || path.startsWith(ApiVersion.PREFIX + "/");
        }

        private static boolean isExemptPath(String path) {
            return ALLOWED_EXACT_PATHS.contains(path)
                    || ALLOWED_PATH_PREFIXES.stream().anyMatch(path::startsWith);
        }
    }
}
