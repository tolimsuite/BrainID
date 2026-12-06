package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.web.security.CorsProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.Ordered;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Conditional(CorsAutoConfiguration.AllowedOriginsConfigured.class)
@EnableConfigurationProperties(CorsProperties.class)
public class CorsAutoConfiguration {

    @Bean
    FilterRegistrationBean<CorsFilter> apiCorsFilter(CorsProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> allowedOrigins = properties.getAllowedOrigins();
        boolean wildcard = allowedOrigins.stream().anyMatch(origin -> origin.contains("*"));
        if (wildcard) {
            // Credentialed wildcard origins are rejected by the specification, so patterns keep them usable.
            configuration.setAllowedOriginPatterns(allowedOrigins);
        } else {
            configuration.setAllowedOrigins(allowedOrigins);
        }
        configuration.setAllowedMethods(properties.getAllowedMethods());
        configuration.setAllowedHeaders(properties.getAllowedHeaders());
        configuration.setAllowCredentials(properties.isAllowCredentials());
        configuration.setMaxAge(properties.getMaxAge());
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(ApiVersion.PREFIX + "/**", configuration);
        FilterRegistrationBean<CorsFilter> registration =
                new FilterRegistrationBean<>(new CorsFilter(source));
        registration.setName("apiCorsFilter");
        registration.addUrlPatterns(ApiVersion.PREFIX + "/*");
        // Run after the security header filter so preflight responses carry the headers as well.
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        return registration;
    }

    // The gateway already answers cross-origin requests, so this filter stays off until origins are configured.
    static final class AllowedOriginsConfigured implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String origins = context.getEnvironment().getProperty("brainid.web.cors.allowed-origins");
            return origins != null && !origins.isBlank();
        }
    }
}