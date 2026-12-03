package cn.tolim.brainid.communal.authentication.provider.passkey.autoconfigure;

import cn.tolim.brainid.communal.authentication.provider.passkey.config.PasskeyProperties;
import cn.tolim.brainid.communal.authentication.provider.passkey.manager.PasskeyManager;
import cn.tolim.brainid.communal.authentication.provider.passkey.service.PasskeyService;
import cn.tolim.brainid.communal.authentication.provider.passkey.service.impl.PasskeyServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@ConditionalOnProperty(prefix = "brainid.login.passkey", name = "enabled",
        havingValue = "true")
@EnableConfigurationProperties(PasskeyProperties.class)
@EnableScheduling
@ComponentScan(basePackages = "cn.tolim.brainid.communal.authentication.provider.passkey")
public class PasskeyAutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(PasskeyAutoConfiguration.class);

    public PasskeyAutoConfiguration() {
        _logger.info("BrainID Passkey module is being initialized");
    }

    @Bean
    @ConditionalOnMissingBean
    PasskeyService passkeyService(PasskeyProperties passkeyProperties) {
        _logger.debug("Creating PasskeyService bean");
        passkeyProperties.validateConfiguration();
        return new PasskeyServiceImpl();
    }

    @Bean
    @ConditionalOnMissingBean
    PasskeyManager passkeyManager() {
        _logger.debug("Creating PasskeyManager bean");
        return new PasskeyManager();
    }
}
