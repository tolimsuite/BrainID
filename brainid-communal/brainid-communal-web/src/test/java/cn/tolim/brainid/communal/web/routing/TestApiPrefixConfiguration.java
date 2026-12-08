package cn.tolim.brainid.communal.web.routing;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.ErrorProbeController;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@TestConfiguration(proxyBeanMethods = false)
public class TestApiPrefixConfiguration implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(prefixWithoutTrailingSlash(), type -> type == ErrorProbeController.class);
    }

    private static String prefixWithoutTrailingSlash() {
        return ApiVersion.PREFIX.substring(0, ApiVersion.PREFIX.length() - 1);
    }
}