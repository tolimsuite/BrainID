package cn.tolim.brainid.protocol.saml2.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class SamlWebConfiguration implements WebMvcConfigurer {

    private static final String SAML_CONTROLLER_PACKAGE = "cn.tolim.brainid.protocol.saml2.web";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(
                ApiVersion.path("saml2"), HandlerTypePredicate.forBasePackage(SAML_CONTROLLER_PACKAGE));
    }
}