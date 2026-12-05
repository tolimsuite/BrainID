package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.sso.uc.UcAuthenticationInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class OauthApprovalWebConfiguration implements WebMvcConfigurer {

    private final UcAuthenticationInterceptor authenticationInterceptor;

    public OauthApprovalWebConfiguration(UcAuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authenticationInterceptor)
                .addPathPatterns(ApiVersion.PREFIX + "/sign/device");
    }
}