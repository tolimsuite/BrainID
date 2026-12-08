package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.sso.web.SsoAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
public class SsoConfiguration {

    @Bean
    public SsoAuthenticationEntryPoint ssoAuthenticationEntryPoint(JsonMapper jsonMapper) {
        return new SsoAuthenticationEntryPoint(jsonMapper);
    }
}