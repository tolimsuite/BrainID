package cn.tolim.brainid.protocol.oauth2.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationServerMetadata;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

class CapabilityMetadataCustomizerTest {

    private static final List<String> SUPPORTED_GRANTS = List.of(
            AuthorizationGrantType.AUTHORIZATION_CODE.getValue(),
            AuthorizationGrantType.REFRESH_TOKEN.getValue(),
            AuthorizationGrantType.CLIENT_CREDENTIALS.getValue(),
            AuthorizationGrantType.DEVICE_CODE.getValue());

    private final CapabilityMetadataCustomizer customizer = new CapabilityMetadataCustomizer();

    @Test
    void advertisesOnlyImplementedGrantTypesInOAuth2Metadata() {
        OAuth2AuthorizationServerMetadata.Builder builder = OAuth2AuthorizationServerMetadata.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .responseType("code")
                .grantType(AuthorizationGrantType.TOKEN_EXCHANGE.getValue())
                .grantType(AuthorizationGrantType.JWT_BEARER.getValue())
                .tlsClientCertificateBoundAccessTokens(true)
                .codeChallengeMethod("S256");

        customizer.customize(builder);

        OAuth2AuthorizationServerMetadata metadata = builder.build();
        assertThat(metadata.getGrantTypes()).containsExactlyElementsOf(SUPPORTED_GRANTS);
        assertThat(metadata.getClaims()).doesNotContainKey("tls_client_certificate_bound_access_tokens");
        assertThat(metadata.getClaims()).containsEntry("code_challenge_methods_supported", List.of("S256"));
    }

    @Test
    void advertisesOnlyImplementedGrantTypesInOidcMetadata() {
        OidcProviderConfiguration.Builder builder = OidcProviderConfiguration.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .jwkSetUrl("https://sso.example.com/oauth2/jwks")
                .responseType("code")
                .subjectType("public")
                .idTokenSigningAlgorithm("RS256")
                .grantType(AuthorizationGrantType.TOKEN_EXCHANGE.getValue())
                .tlsClientCertificateBoundAccessTokens(true);

        customizer.customize(builder);

        OidcProviderConfiguration metadata = builder.build();
        assertThat(metadata.getGrantTypes()).containsExactlyElementsOf(SUPPORTED_GRANTS);
        assertThat(metadata.getClaims()).doesNotContainKey("tls_client_certificate_bound_access_tokens");
    }

    @Test
    void keepsUnrelatedAdvertisedClaims() {
        OAuth2AuthorizationServerMetadata.Builder builder = OAuth2AuthorizationServerMetadata.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .responseType("code")
                .claim("custom", Map.of("key", "value"));

        customizer.customize(builder);

        assertThat(builder.build().getClaims()).containsEntry("custom", Map.of("key", "value"));
    }
}