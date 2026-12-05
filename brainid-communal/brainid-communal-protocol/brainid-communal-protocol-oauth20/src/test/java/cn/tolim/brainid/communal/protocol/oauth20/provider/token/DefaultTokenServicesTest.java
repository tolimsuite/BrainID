package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultTokenServicesTest {

    @Test
    void refreshTokenRotationRejectsReusedToken() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        OAuth2AccessToken initial = services.createAccessToken(authentication());
        String oldRefreshToken = initial.getRefreshToken().getValue();

        OAuth2AccessToken rotated = services.refreshAccessToken(oldRefreshToken, refreshRequest());
        String newRefreshToken = rotated.getRefreshToken().getValue();

        assertThat(newRefreshToken).isNotEqualTo(oldRefreshToken);
        assertThat(tokenStore.readRefreshToken(oldRefreshToken)).isNull();
        assertThat(tokenStore.readRefreshToken(newRefreshToken)).isNotNull();
        assertThatThrownBy(() -> services.refreshAccessToken(oldRefreshToken, refreshRequest()))
                .isInstanceOf(InvalidGrantException.class);
    }

    @Test
    void revokeRefreshTokenRequiresOwningClient() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        OAuth2AccessToken initial = services.createAccessToken(authentication());
        String refreshToken = initial.getRefreshToken().getValue();

        assertThat(services.revokeToken(refreshToken, "other-client")).isFalse();
        assertThat(tokenStore.readRefreshToken(refreshToken)).isNotNull();
        assertThat(services.revokeToken(refreshToken, "client-1")).isTrue();
        assertThat(tokenStore.readRefreshToken(refreshToken)).isNull();
        assertThat(tokenStore.readAccessToken(initial.getValue())).isNull();
    }

    @Test
    void rejectsAccessTokenWhenSessionEnded() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        SessionManager sessionManager = mock(SessionManager.class);
        services.setSessionManager(sessionManager);
        OAuth2Authentication authentication = authenticationWithSession("session-1");
        tokenStore.storeAccessToken(new DefaultOAuth2AccessToken("token-1"), authentication);
        when(sessionManager.get("session-1")).thenReturn(null);

        assertThatThrownBy(() -> services.loadAuthentication("token-1"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("Session has ended");
    }

    @Test
    void passwordGrantCreatesTheSessionThatBacksTheAccessToken() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        SessionManager sessionManager = mock(SessionManager.class);
        AppsService appsService = mock(AppsService.class);
        when(appsService.get("client-1", true)).thenReturn(mock(Apps.class));
        services.setSessionManager(sessionManager);
        services.setAppsService(appsService);
        when(sessionManager.get("session-1")).thenReturn(null);
        OAuth2Authentication authentication = authenticationWithSessionAndGrant(
                "session-1", "password");

        services.createAccessToken(authentication);

        org.mockito.ArgumentCaptor<Session> sessionCaptor =
                org.mockito.ArgumentCaptor.forClass(Session.class);
        verify(sessionManager).create(eq("session-1"), sessionCaptor.capture());
        assertThat(sessionCaptor.getValue().getUserId()).isEqualTo("user-1");
        assertThat(sessionCaptor.getValue().getAuthentication())
                .isSameAs(authentication.getUserAuthentication());
    }

    @Test
    void acceptsAccessTokenWhileSessionExists() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        SessionManager sessionManager = mock(SessionManager.class);
        services.setSessionManager(sessionManager);
        OAuth2Authentication authentication = authenticationWithSession("session-1");
        tokenStore.storeAccessToken(new DefaultOAuth2AccessToken("token-1"), authentication);
        when(sessionManager.get("session-1")).thenReturn(new Session("session-1"));

        assertThat(services.loadAuthentication("token-1")).isSameAs(authentication);
    }

    private OAuth2Authentication authenticationWithSession(String sessionId) {
        return authenticationWithSessionAndGrant(sessionId, "authorization_code");
    }

    private OAuth2Authentication authenticationWithSessionAndGrant(String sessionId,
                                                                    String grantType) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId("user-1");
        userInfo.setUsername("alice");
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId(sessionId);
        UsernamePasswordAuthenticationToken userAuthentication =
                new UsernamePasswordAuthenticationToken(principal, "", List.of());
        OAuth2Request request = new OAuth2Request(
                Map.of("grant_type", grantType, "client_id", "client-1"),
                "client-1", Set.of(), true, Set.of("openid"), Set.of(), null,
                Set.of("code"), null, null, Map.of());
        return new OAuth2Authentication(request, userAuthentication);
    }

    private DefaultTokenServices services(InMemoryTokenStore tokenStore) {
        DefaultTokenServices services = new DefaultTokenServices();
        services.setTokenStore(tokenStore);
        services.setSupportRefreshToken(true);
        services.setAccessTokenValiditySeconds(3600);
        services.setRefreshTokenValiditySeconds(3600);
        return services;
    }

    private OAuth2Authentication authentication() {
        return new OAuth2Authentication(request(), null);
    }

    private OAuth2Request request() {
        return new OAuth2Request(
                Map.of(), "client-1", Set.of(), true, Set.of("openid"), Set.of(),
                null, Set.of("refresh_token"), null, null, Map.of());
    }

    private TokenRequest refreshRequest() {
        return new TokenRequest(Map.of(), "client-1", Set.of(), "refresh_token");
    }
}
