package cn.tolim.brainid.oapi.sdk.autoconfigure;

import cn.tolim.brainid.oapi.sdk.adapter.ServletFilter;
import cn.tolim.brainid.oapi.sdk.auth.Auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Spring Boot auto-configuration registering {@link Auth} and the servlet filter. */
@org.springframework.boot.autoconfigure.AutoConfiguration
@EnableConfigurationProperties(Properties.class)
public class AutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Auth brainIDAuth(Properties properties) {
        return new Auth(properties.toConfig());
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
            "jakarta.servlet.Filter",
            "org.springframework.boot.web.servlet.FilterRegistrationBean"
    })
    static class ServletFilterConfiguration {

        @Bean
        @ConditionalOnMissingBean(name = "brainIDServletFilterRegistration")
        public FilterRegistrationBean<ServletFilter> brainIDServletFilterRegistration(
                Auth auth, Properties properties) {
            ServletFilter filter = new ServletFilter(auth, properties.getProtectedPrefixes());
            FilterRegistrationBean<ServletFilter> registration = new FilterRegistrationBean<>(filter);
            registration.setName("brainIDServletFilter");
            registration.addUrlPatterns("/*");
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
            return registration;
        }
    }
}
