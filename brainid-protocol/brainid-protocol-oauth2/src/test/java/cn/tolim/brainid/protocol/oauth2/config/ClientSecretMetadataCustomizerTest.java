package cn.tolim.brainid.protocol.oauth2.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationServerMetadata;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

class ClientSecretMetadataCustomizerTest {

    private static final List<String> TOKEN_ENDPOINT_METHODS = List.of(
            ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue(),
            ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue(),
            ClientAuthenticationMethod.NONE.getValue());

    private static final List<String> CONFIDENTIAL_METHODS = List.of(
            ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue(),
            ClientAuthenticationMethod.CLIENT_SECRET_POST.getValue());

    private final ClientSecretMetadataCustomizer customizer = new ClientSecretMetadataCustomizer();

    @Test
    void advertisesTheSupportedClientAuthenticationMethodsInOAuth2Metadata() {
        OAuth2AuthorizationServerMetadata.Builder builder = OAuth2AuthorizationServerMetadata.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .responseType("code")
                .tokenEndpointAuthenticationMethods(methods -> {
                    methods.clear();
                    methods.add(ClientAuthenticationMethod.PRIVATE_KEY_JWT.getValue());
                })
                .tokenRevocationEndpointAuthenticationMethods(methods -> methods.add("tls_client_auth"))
                .tokenIntrospectionEndpointAuthenticationMethods(methods -> methods.add("tls_client_auth"));

        customizer.customize(builder);

        OAuth2AuthorizationServerMetadata metadata = builder.build();
        assertThat(metadata.getTokenEndpointAuthenticationMethods()).containsExactlyElementsOf(TOKEN_ENDPOINT_METHODS);
        assertThat(metadata.getTokenRevocationEndpointAuthenticationMethods())
                .containsExactlyElementsOf(CONFIDENTIAL_METHODS);
        assertThat(metadata.getTokenIntrospectionEndpointAuthenticationMethods())
                .containsExactlyElementsOf(CONFIDENTIAL_METHODS);
    }

    @Test
    void advertisesTheSupportedClientAuthenticationMethodsInOidcMetadata() {
        OidcProviderConfiguration.Builder builder = OidcProviderConfiguration.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .jwkSetUrl("https://sso.example.com/oauth2/jwks")
                .responseType("code")
                .subjectType("public")
                .idTokenSigningAlgorithm("RS256")
                .tokenEndpointAuthenticationMethods(methods -> {
                    methods.clear();
                    methods.add(ClientAuthenticationMethod.PRIVATE_KEY_JWT.getValue());
                })
                .tokenRevocationEndpointAuthenticationMethods(methods -> methods.add("tls_client_auth"))
                .tokenIntrospectionEndpointAuthenticationMethods(methods -> methods.add("tls_client_auth"));

        customizer.customize(builder);

        OidcProviderConfiguration metadata = builder.build();
        assertThat(metadata.getTokenEndpointAuthenticationMethods()).containsExactlyElementsOf(TOKEN_ENDPOINT_METHODS);
        assertThat(metadata.getTokenRevocationEndpointAuthenticationMethods())
                .containsExactlyElementsOf(CONFIDENTIAL_METHODS);
        assertThat(metadata.getTokenIntrospectionEndpointAuthenticationMethods())
                .containsExactlyElementsOf(CONFIDENTIAL_METHODS);
    }
}