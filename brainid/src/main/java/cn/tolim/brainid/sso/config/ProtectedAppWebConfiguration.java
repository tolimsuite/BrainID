package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ProtectedAppWebConfiguration implements WebMvcConfigurer {

    private final AppsService appsService;

    public ProtectedAppWebConfiguration(AppsService appsService) {
        this.appsService = appsService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ProtectedAppInterceptor(appsService))
                .addPathPatterns(ApiVersion.PREFIX + "/authz/**");
    }
}