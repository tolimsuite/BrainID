package cn.tolim.brainid.communal.protocol.oauth20.provider.userinfo.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.scope.ScopePermissionService;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken.OIDCIdTokenEnhancer;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserInfoOIDCEndpointTest {

    private static final String SIGNING_KEY =
            "0123456789012345678901234567890123456789012345678901234567890123";

    @Test
    void rejectsSigningResponseWithoutConfiguredSignatureAlgorithm() {
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        JWTClaimsSet claims = claims();

        for (String signature : List.of("", "none")) {
            BaseClientDetails client = client("SIGNING", signature);
            assertThatThrownBy(() -> endpoint.serializeUserInfo(
                    client, claims, new MockHttpServletResponse()))
                    .isInstanceOf(OAuth2Exception.class)
                    .hasMessageContaining("signing algorithm");
        }
    }

    @Test
    void rejectsUnknownUserInfoResponseWithoutPlainJwtFallback() {
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        BaseClientDetails client = client("UNKNOWN", "HS256");

        assertThatThrownBy(() -> endpoint.serializeUserInfo(
                client, claims(), new MockHttpServletResponse()))
                .isInstanceOf(OAuth2Exception.class)
                .hasMessageContaining("Unsupported");
    }

    @Test
    void rejectsSigningFailureWithoutReturningPlainJwt() {
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        BaseClientDetails client = client("SIGNING", "RS256");

        assertThatThrownBy(() -> endpoint.serializeUserInfo(
                client, claims(), new MockHttpServletResponse()))
                .isInstanceOf(OAuth2Exception.class)
                .hasMessageContaining("signing failed");
    }

    @Test
    void returnsSignedJwtForSigningResponse() {
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        BaseClientDetails client = client("SIGNING", "HS256");

        String token = endpoint.serializeUserInfo(
                client, claims(), new MockHttpServletResponse());

        assertThat(token.split("\\.")).hasSize(3);
        assertThat(token.split("\\.")[2]).isNotBlank();
    }

    @Test
    void addsPermissionClaimsResolvedForTheClientInstitution() {
        ScopePermissionService scopePermissionService = mock(ScopePermissionService.class);
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        endpoint.setScopePermissionService(scopePermissionService);
        endpoint.setPermissionClaimsEnabled(true);
        BaseClientDetails client = client("NORMAL", "none");
        client.setInstId("inst-1");
        when(scopePermissionService.permissions("inst-1", "client-1", Set.of("orders")))
                .thenReturn(Set.of("orders.read"));

        JWTClaimsSet enriched = endpoint.withPermissionClaims(claims(), client,
                Set.of("orders"));

        assertThat(enriched.getClaim(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM))
                .isEqualTo(Set.of("orders.read"));
        assertThat(enriched.getSubject()).isEqualTo("alice");
    }

    @Test
    void addsNoPermissionClaimsWhenDisabled() {
        ScopePermissionService scopePermissionService = mock(ScopePermissionService.class);
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        endpoint.setScopePermissionService(scopePermissionService);
        JWTClaimsSet claims = claims();

        assertThat(endpoint.withPermissionClaims(claims, client("NORMAL", "none"),
                Set.of("orders")))
                .isSameAs(claims);
        verifyNoInteractions(scopePermissionService);
    }

    @Test
    void addsNoPermissionClaimsForUnmappedScopes() {
        ScopePermissionService scopePermissionService = mock(ScopePermissionService.class);
        UserInfoOIDCEndpoint endpoint = new UserInfoOIDCEndpoint();
        endpoint.setScopePermissionService(scopePermissionService);
        endpoint.setPermissionClaimsEnabled(true);
        BaseClientDetails client = client("NORMAL", "none");
        client.setInstId("inst-1");
        when(scopePermissionService.permissions("inst-1", "client-1", Set.of("profile")))
                .thenReturn(Set.of());
        JWTClaimsSet claims = claims();

        assertThat(endpoint.withPermissionClaims(claims, client, Set.of("profile")))
                .isSameAs(claims);
    }

    private BaseClientDetails client(String userInfoResponse, String signature) {
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("client-1");
        client.setUserInfoResponse(userInfoResponse);
        client.setSignature(signature);
        client.setSignatureKey(SIGNING_KEY);
        return client;
    }

    private JWTClaimsSet claims() {
        return new JWTClaimsSet.Builder()
                .subject("alice")
                .audience("client-1")
                .build();
    }
}
