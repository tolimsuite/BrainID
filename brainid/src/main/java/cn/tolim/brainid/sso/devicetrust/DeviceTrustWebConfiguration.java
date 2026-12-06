package cn.tolim.brainid.sso.devicetrust;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.sso.uc.UcAuthenticationInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class DeviceTrustWebConfiguration implements WebMvcConfigurer {

    private final UcAuthenticationInterceptor authenticationInterceptor;

    public DeviceTrustWebConfiguration(UcAuthenticationInterceptor authenticationInterceptor) {
        this.authenticationInterceptor = authenticationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Device registration runs outside UC paths but needs the same bearer authentication guard.
        registry.addInterceptor(authenticationInterceptor)
                .addPathPatterns(ApiVersion.PREFIX + "/sign/device/**");
    }
}