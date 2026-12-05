package cn.tolim.brainid.communal.data.action;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ActionHttpConfiguration {

    @Bean
    ActionHttpTransport actionHttpTransport() {
        return new JdkActionHttpTransport();
    }
}