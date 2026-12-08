package cn.tolim.brainid.protocol.oauth2.consent;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

@Configuration(proxyBeanMethods = false)
public class ConsentPageConfiguration {

    @Bean
    public ConsentPageService consentPageService(
            RegisteredClientRepository clients, OAuth2AuthorizationConsentService consents) {
        return new ConsentPageService(clients, consents);
    }

    @Bean
    public ConsentPageRenderer consentPageRenderer() {
        return new ConsentPageRenderer();
    }
}