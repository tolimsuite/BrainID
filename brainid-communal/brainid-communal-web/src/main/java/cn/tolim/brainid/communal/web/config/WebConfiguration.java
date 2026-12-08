package cn.tolim.brainid.communal.web.config;

import java.util.List;

import cn.tolim.brainid.communal.web.error.ApiExceptionHandler;
import cn.tolim.brainid.communal.web.filter.RequestContextFilter;
import cn.tolim.brainid.communal.web.pagination.PageQueryArgumentResolver;
import cn.tolim.brainid.communal.web.routing.ApiPrefixFilter;
import cn.tolim.brainid.communal.web.xss.XssFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
public class WebConfiguration implements WebMvcConfigurer {

    @Bean
    public RequestContextFilter requestContextBindingFilter() {
        return new RequestContextFilter();
    }

    @Bean
    public ApiPrefixFilter apiPrefixFilter(JsonMapper jsonMapper) {
        return new ApiPrefixFilter(jsonMapper);
    }

    @Bean
    public XssFilter xssFilter() {
        return new XssFilter();
    }

    @Bean
    public ApiExceptionHandler apiExceptionHandler() {
        return new ApiExceptionHandler();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new PageQueryArgumentResolver());
    }
}