package cn.tolim.brainid.core.session.config;

import cn.tolim.brainid.core.session.login.LoginSessions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SessionConfiguration {

    @Bean
    public LoginSessions loginSessions() {
        return new LoginSessions();
    }
}