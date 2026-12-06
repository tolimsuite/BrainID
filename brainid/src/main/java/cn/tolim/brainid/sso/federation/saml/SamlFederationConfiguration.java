package cn.tolim.brainid.sso.federation.saml;

import org.opensaml.DefaultBootstrap;
import org.opensaml.xml.ConfigurationException;
import org.opensaml.xml.parse.BasicParserPool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SamlFederationConfiguration {

    @Bean
    SamlFederationProtocol samlFederationProtocol(
            @Value("${brainid.saml.v20.enabled:false}") boolean idpEnabled)
            throws ConfigurationException {
        if (!idpEnabled) {
            // The SAML IdP auto-configuration bootstraps OpenSAML only when its own flag is on.
            DefaultBootstrap.bootstrap();
        }
        BasicParserPool parserPool = new BasicParserPool();
        return new SamlFederationProtocol(parserPool,
                new SamlFederationProtocol.HTTPRedirectSignEncoder());
    }
}