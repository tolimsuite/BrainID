package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class UcWebConfiguration implements WebMvcConfigurer {

    private final UcAuthenticationInterceptor authenticationInterceptor;

    public UcWebConfiguration(UcAuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authenticationInterceptor)
                .addPathPatterns(ApiVersion.PREFIX + "/uc/**");
    }
}