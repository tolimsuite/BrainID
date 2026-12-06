package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.web.security.CsrfProperties;
import cn.tolim.brainid.communal.web.security.CsrfTokenFilter;
import cn.tolim.brainid.communal.web.security.CsrfTokenService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "brainid.web.csrf", name = "enabled",
        havingValue = "true")
@EnableConfigurationProperties(CsrfProperties.class)
public class CsrfAutoConfiguration {

    @Bean
    CsrfTokenService csrfTokenService(CsrfProperties properties) {
        return new CsrfTokenService(properties);
    }

    @Bean
    FilterRegistrationBean<CsrfTokenFilter> csrfTokenFilter(CsrfTokenService tokenService) {
        FilterRegistrationBean<CsrfTokenFilter> registration =
                new FilterRegistrationBean<>(new CsrfTokenFilter(tokenService));
        registration.addUrlPatterns("/*");
        registration.setName("csrfTokenFilter");
        // Run after the CORS and security header filters so rejected preflights never need a token.
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 30);
        return registration;
    }
}