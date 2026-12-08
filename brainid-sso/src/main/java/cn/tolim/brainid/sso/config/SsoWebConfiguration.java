package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class SsoWebConfiguration implements WebMvcConfigurer {

    private static final String WEB_PACKAGE = "cn.tolim.brainid.sso.web";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(ApiVersion.path("auth"), HandlerTypePredicate.forBasePackage(WEB_PACKAGE));
    }
}