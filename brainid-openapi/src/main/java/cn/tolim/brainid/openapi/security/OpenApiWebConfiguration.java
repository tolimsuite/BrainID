package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class OpenApiWebConfiguration implements WebMvcConfigurer {

    private final RestApiAuthenticationInterceptor authenticationInterceptor;

    public OpenApiWebConfiguration(
            RestApiAuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authenticationInterceptor)
                .addPathPatterns(ApiVersion.PREFIX + "/open/idm/**");
    }
}