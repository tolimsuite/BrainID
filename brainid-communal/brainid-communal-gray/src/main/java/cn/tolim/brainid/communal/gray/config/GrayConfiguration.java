package cn.tolim.brainid.communal.gray.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import cn.tolim.brainid.communal.gray.policy.GrayPolicy;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GrayProperties.class)
public class GrayConfiguration {

    @Bean
    public GrayPolicy grayPolicy(GrayProperties properties) {
        return new GrayPolicy(properties.mode(), properties.percentage(), properties.allowList());
    }
}