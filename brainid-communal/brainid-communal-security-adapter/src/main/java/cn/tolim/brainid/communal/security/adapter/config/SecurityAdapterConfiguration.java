package cn.tolim.brainid.communal.security.adapter.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import cn.tolim.brainid.communal.security.adapter.jwt.JwtAdapterProperties;
import cn.tolim.brainid.communal.security.adapter.jwt.SaTokenJwtVerifier;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtAdapterProperties.class)
public class SecurityAdapterConfiguration {

    @Bean
    public JwtTokenVerifier jwtTokenVerifier(JwtAdapterProperties properties) {
        return new SaTokenJwtVerifier(properties);
    }
}