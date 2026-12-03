package cn.tolim.brainid.communal.authentication.provider.autoconfigure;

import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.core.config.LoginConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class CasAuthnAutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(CasAuthnAutoConfiguration.class);

    @Bean
    CasTrustLoginService casTrustLoginService(LoginConfig loginConfig) {
        CasTrustLoginService casTrustLoginService = new CasTrustLoginService(
                loginConfig.getCasServerUrlPrefix(),
                loginConfig.getCasService());
        _logger.debug("CAS Login Service init.");
        return casTrustLoginService;
    }

}
