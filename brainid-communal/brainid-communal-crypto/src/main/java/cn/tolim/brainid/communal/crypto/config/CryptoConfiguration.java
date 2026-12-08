package cn.tolim.brainid.communal.crypto.config;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CryptoProperties.class)
public class CryptoConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(CryptoFacade.class)
    public CryptoFacade cryptoFacade(CryptoProperties properties) {
        return CryptoFacade.create(properties.toSettings());
    }
}