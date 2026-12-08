package cn.tolim.brainid.protocol.scim.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.web.ScimRequestMediaTypeInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class ScimWebConfiguration implements WebMvcConfigurer {

    private static final String SCIM_CONTROLLER_PACKAGE = "cn.tolim.brainid.protocol.scim.web";
    private static final String SCIM_PATH_PREFIX = ApiVersion.path("scim/v2");

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(
                SCIM_PATH_PREFIX,
                HandlerTypePredicate.forBasePackage(SCIM_CONTROLLER_PACKAGE));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ScimRequestMediaTypeInterceptor())
                .addPathPatterns(SCIM_PATH_PREFIX + "/**");
    }
}