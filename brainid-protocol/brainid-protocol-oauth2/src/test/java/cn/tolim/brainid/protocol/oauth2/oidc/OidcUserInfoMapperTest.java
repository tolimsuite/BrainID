package cn.tolim.brainid.protocol.oauth2.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationContext;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationToken;

class OidcUserInfoMapperTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final RegisteredClient REGISTERED_CLIENT = RegisteredClient.withId("1")
            .clientId("reports-client")
            .clientSecret("argon2id$stored-hash")
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://portal.example.com/callback")
            .scope(OidcScopes.OPENID)
            .scope(OidcScopes.PROFILE)
            .build();

    private final OidcUserInfoMapper mapper = new OidcUserInfoMapper(new OidcClaimsResolver(List.of(
            subjectId -> Map.of("preferred_username", "alice", "name", "Alice Doe",
                    "account_id", "42", "email", "alice@example.com", "sub", "provider-sub"))));

    @Test
    void returnsOnlyClaimsRequestedByTheAuthorizedScopes() {
        OidcUserInfo userInfo = mapper.apply(context(Set.of(OidcScopes.OPENID, OidcScopes.PROFILE)));

        assertThat(userInfo.getClaims())
                .containsEntry("sub", "42")
                .containsEntry("preferred_username", "alice")
                .containsEntry("name", "Alice Doe")
                .containsEntry("account_id", "42")
                .doesNotContainKey("email");
    }

    @Test
    void dropsProfileClaimsWithoutTheProfileScope() {
        OidcUserInfo userInfo = mapper.apply(context(Set.of(OidcScopes.OPENID)));

        assertThat(userInfo.getClaims())
                .containsEntry("sub", "42")
                .containsEntry("account_id", "42")
                .doesNotContainKeys("preferred_username", "name");
    }

    @Test
    void neverLetsAProviderOverrideTheSubject() {
        OidcUserInfo userInfo = mapper.apply(context(Set.of(OidcScopes.OPENID, OidcScopes.PROFILE)));

        assertThat(userInfo.getClaims()).containsEntry("sub", "42");
    }

    private static OidcUserInfoAuthenticationContext context(Set<String> scopes) {
        OidcIdToken idToken = new OidcIdToken("id-token", ISSUED_AT, ISSUED_AT.plusSeconds(300),
                Map.of("sub", "42", "iss", "https://sso.example.com", "account_id", "42"));
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "access-token", ISSUED_AT, ISSUED_AT.plusSeconds(300), scopes);
        OAuth2Authorization authorization = OAuth2Authorization.withRegisteredClient(REGISTERED_CLIENT)
                .id("authorization-1")
                .principalName("42")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(scopes)
                .token(idToken)
                .accessToken(accessToken)
                .build();
        OidcUserInfoAuthenticationToken authentication = new OidcUserInfoAuthenticationToken(
                UsernamePasswordAuthenticationToken.authenticated("42", null, List.of()));
        return OidcUserInfoAuthenticationContext.with(authentication)
                .accessToken(accessToken)
                .authorization(authorization)
                .build();
    }
}