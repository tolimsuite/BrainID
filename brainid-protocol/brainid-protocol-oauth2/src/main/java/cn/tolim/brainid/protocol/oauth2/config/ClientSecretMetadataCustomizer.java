package cn.tolim.brainid.protocol.oauth2.config;

import java.util.List;

import cn.tolim.brainid.protocol.oauth2.oidc.OidcProviderMetadataCustomizer;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationServerMetadata;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

public final class ClientSecretMetadataCustomizer
        implements OAuth2ServerMetadataCustomizer, OidcProviderMetadataCustomizer {

    @Override
    public void customize(OAuth2AuthorizationServerMetadata.Builder builder) {
        builder.tokenEndpointAuthenticationMethods(ClientSecretMetadataCustomizer::tokenEndpointMethods)
                .tokenRevocationEndpointAuthenticationMethods(ClientSecretMetadataCustomizer::confidentialMethods)
                .tokenIntrospectionEndpointAuthenticationMethods(
                        ClientSecretMetadataCustomizer::confidentialMethods);
    }

    @Override
    public void customize(OidcProviderConfiguration.Builder builder) {
        builder.tokenEndpointAuthenticationMethods(ClientSecretMetadataCustomizer::tokenEndpointMethods)
                .tokenRevocationEndpointAuthenticationMethods(ClientSecretMetadataCustomizer::confidentialMethods)
                .tokenIntrospectionEndpointAuthenticationMethods(
                        ClientSecretMetadataCustomizer::confidentialMethods);
    }

    private static void tokenEndpointMethods(List<String> methods) {
        methods.clear();
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue());
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue());
        // public clients authenticate with a client_id only and are bound to PKCE
        methods.add(ClientAuthenticationMethod.NONE.getValue());
    }

    private static void confidentialMethods(List<String> methods) {
        methods.clear();
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue());
        methods.add(ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue());
    }
}