package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthRefreshTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.RefreshTokenReuseException;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthTokenRefreshPointTest {

    @Test
    void refreshesOnlyThroughPrefixedPostEndpoint() throws Exception {
        AuthTokenService authTokenService = mock(AuthTokenService.class);
        AuthRefreshTokenService refreshTokenService = mock(AuthRefreshTokenService.class);
        SessionManager sessionManager = mock(SessionManager.class);
        Session session = mock(Session.class);
        var authentication = new UsernamePasswordAuthenticationToken("alice", null);
        AuthJwt authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh", 60, null,
                "id", "name", "alice", "Alice", "alice@example.test",
                "inst", "BrainID", 0, List.of());

        when(refreshTokenService.validateJwtToken("refresh")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("refresh")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("refresh", authentication))
                .thenReturn("refresh-2");
        when(authTokenService.genAuthJwt(authentication, "refresh-2"))
                .thenReturn(authJwt);

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthTokenRefreshPoint(
                        authTokenService, refreshTokenService, sessionManager))
                .build();

        mockMvc.perform(post(ApiVersion.PREFIX + "/auth/token/refresh")
                        .param("refresh_token", "refresh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value("access"));

        mockMvc.perform(get(ApiVersion.PREFIX + "/auth/token/refresh")
                        .param("refresh_token", "refresh"))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/auth/token/refresh")
                        .param("refresh_token", "refresh"))
                .andExpect(status().isNotFound());
    }

    @Test
    void terminatesSessionWhenRefreshTokenIsReused() throws Exception {
        AuthTokenService authTokenService = mock(AuthTokenService.class);
        AuthRefreshTokenService refreshTokenService = mock(AuthRefreshTokenService.class);
        SessionManager sessionManager = mock(SessionManager.class);
        Session session = mock(Session.class);
        SignPrincipal principal = mock(SignPrincipal.class);
        UserInfo userInfo = mock(UserInfo.class);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null);

        when(refreshTokenService.validateJwtToken("refresh")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("refresh")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("refresh", authentication))
                .thenThrow(new RefreshTokenReuseException("session-1"));
        when(sessionManager.get("session-1")).thenReturn(session);
        when(principal.getUserInfo()).thenReturn(userInfo);
        when(userInfo.getId()).thenReturn("user-1");
        when(userInfo.getUsername()).thenReturn("alice");

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthTokenRefreshPoint(
                        authTokenService, refreshTokenService, sessionManager))
                .build();

        mockMvc.perform(post(ApiVersion.PREFIX + "/auth/token/refresh")
                        .param("refresh_token", "refresh"))
                .andExpect(status().isUnauthorized());

        verify(sessionManager).terminate("session-1", "user-1", "alice");
    }
}
