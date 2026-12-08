package cn.tolim.brainid.protocol.oauth2.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class OAuth2WebConfiguration implements WebMvcConfigurer {

    private static final String WEB_PACKAGE = "cn.tolim.brainid.protocol.oauth2.web";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(ApiVersion.path("oauth2"), HandlerTypePredicate.forBasePackage(WEB_PACKAGE));
    }
}