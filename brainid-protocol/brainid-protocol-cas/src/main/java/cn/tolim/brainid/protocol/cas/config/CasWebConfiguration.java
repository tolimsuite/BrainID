package cn.tolim.brainid.protocol.cas.config;

import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.cas.web.CasQueryParameterResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class CasWebConfiguration implements WebMvcConfigurer {

    private static final String WEB_PACKAGE = "cn.tolim.brainid.protocol.cas.web";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(apiPrefix(), type -> type.getPackageName().equals(WEB_PACKAGE));
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CasQueryParameterResolver());
    }

    private static String apiPrefix() {
        return ApiVersion.PREFIX.substring(0, ApiVersion.PREFIX.length() - 1);
    }
}