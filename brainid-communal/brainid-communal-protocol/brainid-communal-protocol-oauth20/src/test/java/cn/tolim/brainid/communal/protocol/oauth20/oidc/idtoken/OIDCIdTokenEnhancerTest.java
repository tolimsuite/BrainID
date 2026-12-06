package cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken;

import cn.tolim.brainid.communal.data.action.ActionHttpHookService;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.scope.ScopePermissionService;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Date;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OIDCIdTokenEnhancerTest {

    private static final String SIGNING_KEY =
            "0123456789012345678901234567890123456789012345678901234567890123";

    private final ClientDetailsService clientDetailsService = mock(ClientDetailsService.class);
    private final ScopePermissionService scopePermissionService =
            mock(ScopePermissionService.class);

    @Test
    void addsPermissionsToTheAccessTokenWhenMappingsExist() {
        OIDCIdTokenEnhancer enhancer = enhancer(true);
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        when(scopePermissionService.permissions("inst-1", "client-1", Set.of("orders")))
                .thenReturn(Set.of("orders.read"));

        OAuth2AccessToken enhanced = enhancer.enhance(token(),
                authentication(Set.of("orders")));

        assertThat(enhanced.getValue()).isEqualTo("access-token");
        assertThat(enhanced.getExpiration()).isNotNull();
        assertThat(enhanced.getAdditionalInformation())
                .containsEntry(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM, Set.of("orders.read"));
    }

    @Test
    void leavesTokensUnchangedWhenPermissionClaimsAreDisabled() {
        OIDCIdTokenEnhancer enhancer = enhancer(false);
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        OAuth2AccessToken original = token();

        OAuth2AccessToken enhanced = enhancer.enhance(original,
                authentication(Set.of("orders")));

        assertThat(enhanced).isSameAs(original);
        assertThat(enhanced.getAdditionalInformation())
                .doesNotContainKey(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM);
        verifyNoInteractions(scopePermissionService);
    }

    @Test
    void unmappedScopesDoNotChangeTheToken() {
        OIDCIdTokenEnhancer enhancer = enhancer(true);
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        when(scopePermissionService.permissions("inst-1", "client-1", Set.of("profile")))
                .thenReturn(Set.of());
        OAuth2AccessToken original = token();

        OAuth2AccessToken enhanced = enhancer.enhance(original,
                authentication(Set.of("profile")));

        assertThat(enhanced).isSameAs(original);
    }

    @Test
    void addsPermissionsToTheIdTokenWithoutDroppingExistingClaims() throws Exception {
        OIDCIdTokenEnhancer enhancer = enhancer(true);
        BaseClientDetails client = client();
        client.setSignature("HS256");
        client.setSignatureKey(SIGNING_KEY);
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client);
        Set<String> scopes = Set.of(OIDCIdTokenEnhancer.ID_TOKEN_SCOPE, "orders");
        when(scopePermissionService.permissions("inst-1", "client-1", scopes))
                .thenReturn(Set.of("orders.read"));
        // The openid flow resolves the request-scoped user, which is anonymous here.
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));
        try {
            OAuth2AccessToken enhanced = enhancer.enhance(token(), authentication(scopes));

            String idToken = (String) enhanced.getAdditionalInformation().get("id_token");
            assertThat(idToken).isNotBlank();
            JWTClaimsSet claims = SignedJWT.parse(idToken).getJWTClaimsSet();
            assertThat(claims.getStringListClaim(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM))
                    .containsExactly("orders.read");
            assertThat(claims.getSubject()).isEqualTo("client-1");
            assertThat(claims.getAudience()).containsExactly("client-1");
            assertThat(enhanced.getAdditionalInformation())
                    .containsEntry(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM, Set.of("orders.read"));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    private OIDCIdTokenEnhancer enhancer(boolean permissionClaimsEnabled) {
        OIDCIdTokenEnhancer enhancer = new OIDCIdTokenEnhancer();
        enhancer.setClientDetailsService(clientDetailsService);
        enhancer.setAppsService(mock(AppsService.class));
        enhancer.setActionService(mock(ActionService.class));
        enhancer.setActionHttpHookService(mock(ActionHttpHookService.class));
        enhancer.setScopePermissionService(scopePermissionService);
        enhancer.setPermissionClaimsEnabled(permissionClaimsEnabled);
        return enhancer;
    }

    private static BaseClientDetails client() {
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("client-1");
        client.setInstId("inst-1");
        client.setIssuer("https://issuer.example.com");
        return client;
    }

    private static DefaultOAuth2AccessToken token() {
        DefaultOAuth2AccessToken token = new DefaultOAuth2AccessToken("access-token");
        token.setExpiration(new Date(System.currentTimeMillis() + 60_000));
        return token;
    }

    private static OAuth2Authentication authentication(Set<String> scopes) {
        OAuth2Request request = new OAuth2Request(Map.of(), "client-1", Set.of(), true, scopes,
                Set.of(), null, Set.of(), null, null, Map.of());
        return new OAuth2Authentication(request, null);
    }
}