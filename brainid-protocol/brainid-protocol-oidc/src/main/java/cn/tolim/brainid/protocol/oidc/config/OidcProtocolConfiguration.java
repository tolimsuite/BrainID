package cn.tolim.brainid.protocol.oidc.config;

import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcClaimsProvider;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutListener;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcProviderMetadataCustomizer;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;
import cn.tolim.brainid.protocol.oauth2.security.ProtocolTokenExtractor;
import cn.tolim.brainid.protocol.oidc.claims.LocalAccountClaimsProvider;
import cn.tolim.brainid.protocol.oidc.logout.SaTokenLogoutListener;
import cn.tolim.brainid.protocol.oidc.metadata.OidcDiscoveryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OidcProtocolConfiguration {

    @Bean
    public OidcClaimsProvider localAccountClaimsProvider(LocalIdentityRepository accounts) {
        return new LocalAccountClaimsProvider(accounts);
    }

    @Bean
    public OidcProviderMetadataCustomizer oidcDiscoveryCustomizer() {
        return new OidcDiscoveryCustomizer();
    }

    @Bean
    public OidcLogoutListener saTokenLogoutListener(
            ProtocolTokenExtractor tokenExtractor, LoginSessionResolver sessionResolver) {
        return new SaTokenLogoutListener(tokenExtractor, sessionResolver);
    }
}