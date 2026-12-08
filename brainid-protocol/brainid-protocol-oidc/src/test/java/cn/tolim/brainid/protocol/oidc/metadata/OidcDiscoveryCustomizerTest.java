package cn.tolim.brainid.protocol.oidc.metadata;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

class OidcDiscoveryCustomizerTest {

    @Test
    void advertisesTheProfileScopeAndSupportedClaims() {
        OidcProviderConfiguration.Builder builder = OidcProviderConfiguration.builder()
                .issuer("https://sso.example.com")
                .authorizationEndpoint("https://sso.example.com/oauth2/authorize")
                .tokenEndpoint("https://sso.example.com/oauth2/token")
                .jwkSetUrl("https://sso.example.com/oauth2/jwks")
                .responseType("code")
                .subjectType("public")
                .idTokenSigningAlgorithm("RS256")
                .scope(OidcScopes.OPENID);

        new OidcDiscoveryCustomizer().customize(builder);

        OidcProviderConfiguration configuration = builder.build();
        assertThat(configuration.getScopes()).contains(OidcScopes.OPENID, OidcScopes.PROFILE);
        assertThat(configuration.getClaims()).containsEntry("claims_supported", List.of(
                "sub", "name", "preferred_username", "updated_at", "account_id"));
    }
}