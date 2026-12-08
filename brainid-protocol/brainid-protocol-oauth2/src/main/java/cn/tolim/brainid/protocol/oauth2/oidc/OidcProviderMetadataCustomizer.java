package cn.tolim.brainid.protocol.oauth2.oidc;

import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

public interface OidcProviderMetadataCustomizer {

    void customize(OidcProviderConfiguration.Builder builder);
}