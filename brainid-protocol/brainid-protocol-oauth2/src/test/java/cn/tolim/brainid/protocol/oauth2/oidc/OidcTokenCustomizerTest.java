package cn.tolim.brainid.protocol.oauth2.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

class OidcTokenCustomizerTest {

    private final OidcTokenCustomizer customizer = new OidcTokenCustomizer(new OidcClaimsResolver(List.of(
            subjectId -> "42".equals(subjectId)
                    ? Map.of("preferred_username", "alice", "name", "Alice Doe",
                            "account_id", "42", "email", "alice@example.com")
                    : Map.of())));

    @Test
    void addsProfileClaimsWhenTheProfileScopeIsAuthorized() {
        JwtEncodingContext context = context(Set.of(OidcScopes.OPENID, OidcScopes.PROFILE));

        customizer.customize(context);

        assertThat(context.getClaims().build().getClaims())
                .containsEntry("preferred_username", "alice")
                .containsEntry("name", "Alice Doe")
                .containsEntry("account_id", "42")
                .doesNotContainKey("email");
    }

    @Test
    void omitsProfileClaimsWithoutTheProfileScope() {
        JwtEncodingContext context = context(Set.of(OidcScopes.OPENID));

        customizer.customize(context);

        assertThat(context.getClaims().build().getClaims())
                .containsEntry("account_id", "42")
                .doesNotContainKey("preferred_username")
                .doesNotContainKey("name");
    }

    @Test
    void leavesClientCredentialsTokensUntouched() {
        JwtEncodingContext context = contextFor("reports-client", Set.of("reports.read"));

        customizer.customize(context);

        assertThat(context.getClaims().build().getClaims()).doesNotContainKeys("account_id", "name");
    }

    private static JwtEncodingContext context(Set<String> scopes) {
        return contextFor("42", scopes);
    }

    private static JwtEncodingContext contextFor(String subject, Set<String> scopes) {
        RegisteredClient registeredClient = RegisteredClient.withId("1")
                .clientId("reports-client")
                .clientSecret("argon2id$stored-hash")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("https://portal.example.com/callback")
                .scope(OidcScopes.OPENID)
                .scope(OidcScopes.PROFILE)
                .build();
        AuthorizationServerSettings settings = AuthorizationServerSettings.builder()
                .issuer("https://sso.example.com")
                .build();
        AuthorizationServerContext serverContext = new AuthorizationServerContext() {
            @Override
            public String getIssuer() {
                return "https://sso.example.com";
            }

            @Override
            public AuthorizationServerSettings getAuthorizationServerSettings() {
                return settings;
            }
        };
        Authentication principal = UsernamePasswordAuthenticationToken.authenticated(subject, null, List.of());
        return JwtEncodingContext.with(
                        JwsHeader.with(SignatureAlgorithm.RS256),
                        JwtClaimsSet.builder().subject(subject).issuedAt(Instant.parse("2026-01-01T00:00:00Z")))
                .registeredClient(registeredClient)
                .principal(principal)
                .authorizationServerContext(serverContext)
                .authorizedScopes(scopes)
                .tokenType(OAuth2TokenType.ACCESS_TOKEN)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .build();
    }
}