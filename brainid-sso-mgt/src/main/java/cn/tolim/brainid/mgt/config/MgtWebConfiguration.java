package cn.tolim.brainid.mgt.config;

import cn.tolim.brainid.authentication.web.config.AuthenticationWebConfiguration;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class MgtWebConfiguration implements WebMvcConfigurer {

    private static final String MGMT_WEB_PACKAGE = "cn.tolim.brainid.mgt";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        // one registration per prefix: Spring keys path prefixes by prefix, not by predicate
        configurer.addPathPrefix(ApiVersion.path("auth"),
                HandlerTypePredicate.forBasePackage(AuthenticationWebConfiguration.WEB_PACKAGE));
        configurer.addPathPrefix(ApiVersion.path("mgt"),
                HandlerTypePredicate.forBasePackage(MGMT_WEB_PACKAGE));
    }
}