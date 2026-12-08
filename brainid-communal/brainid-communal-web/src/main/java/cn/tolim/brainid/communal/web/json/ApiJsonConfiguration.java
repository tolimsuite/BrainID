package cn.tolim.brainid.communal.web.json;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ApiJsonConfiguration {

    @Bean
    public JsonMapperBuilderCustomizer apiJsonMapperCustomizer() {
        return new ApiJsonMapperCustomizer();
    }
}