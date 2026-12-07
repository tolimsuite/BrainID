package cn.tolim.brainid.federation.saml;

import org.opensaml.messaging.context.MessageContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.xml.impl.BasicParserPool;

@Configuration(proxyBeanMethods = false)
public class SamlFederationConfiguration {

    @Bean
    SamlFederationProtocol samlFederationProtocol(
            @Value("${brainid.saml.v20.enabled:false}") boolean idpEnabled)
            throws ComponentInitializationException {
        SamlBootstrap.initialize();
        BasicParserPool parserPool = new BasicParserPool();
        parserPool.initialize();
        return new SamlFederationProtocol(parserPool,
                new SamlFederationProtocol.HTTPRedirectSignEncoder());
    }
}