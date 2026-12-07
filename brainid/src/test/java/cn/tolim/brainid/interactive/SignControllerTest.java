package cn.tolim.brainid.interactive;

import java.text.ParseException;
import java.util.List;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthRefreshTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.RefreshTokenReuseException;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.support.OAuthExceptionHandler;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SignControllerTest {

    private static final String REFRESH_PATH = ApiVersion.PREFIX + "/sign/auth/token/refresh";

    private final SignService signService = mock(SignService.class);
    private final SessionManager sessionManager = mock(SessionManager.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final AuthRefreshTokenService refreshTokenService = mock(AuthRefreshTokenService.class);
    private final RefreshTokenCookie refreshTokenCookie = new RefreshTokenCookie(
            refreshExpiresConfig(), false);

    @Test
    void logoutWithoutSessionSucceedsAndStillClearsRememberMeCookie() throws ParseException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        SignViews.Envelope<Void> result = controller().logout(request, response);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isNull();
        verifyNoInteractions(sessionManager);
        verify(signService).clearRememberMe(null);
        assertClearedRefreshCookie(response);
    }

    @Test
    void logoutTerminatesTheOnlineSessionAndInvalidatesTheHttpSession() throws ParseException {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setSessionId("session-1");
        SignPrincipal principal = mock(SignPrincipal.class);
        when(principal.getUserInfo()).thenReturn(user);
        when(principal.getSessionId()).thenReturn("session-1");
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION, authentication);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        SignViews.Envelope<Void> result = controller().logout(request, response);

        assertThat(result.code()).isZero();
        assertThat(session.isInvalid()).isTrue();
        verify(sessionManager).terminate("session-1", "user-1", "alice");
        verify(signService).clearRememberMe(user);
        assertClearedRefreshCookie(response);
    }

    @Test
    void refreshesWithTokenReadFromJsonBody() throws Exception {
        Session session = mock(Session.class);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                mock(SignPrincipal.class), null);
        AuthJwt authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh-2", 1800, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
        SignViews.Token token = token("access", "refresh-2");

        when(refreshTokenService.validateJwtToken("refresh")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("refresh")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("refresh", authentication))
                .thenReturn("refresh-2");
        when(authTokenService.genAuthJwt(authentication, "refresh-2")).thenReturn(authJwt);
        when(signService.viewToken(authJwt, null)).thenReturn(token);

        mockMvc().perform(post(REFRESH_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "refresh"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").value("access"))
                .andExpect(jsonPath("$.data.refresh_token").doesNotExist());

        verify(refreshTokenService).validateJwtToken("refresh");
    }

    @Test
    void refreshesWithTokenReadFromTheCookieWithoutABody() throws Exception {
        Session session = mock(Session.class);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                mock(SignPrincipal.class), null);
        AuthJwt authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh-2", 1800, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
        SignViews.Token token = token("access", "refresh-2");

        when(refreshTokenService.validateJwtToken("cookie-refresh")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("cookie-refresh")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("cookie-refresh", authentication))
                .thenReturn("refresh-2");
        when(authTokenService.genAuthJwt(authentication, "refresh-2")).thenReturn(authJwt);
        when(signService.viewToken(authJwt, null)).thenReturn(token);

        mockMvc().perform(post(REFRESH_PATH)
                        .cookie(new Cookie(RefreshTokenCookie.NAME, "cookie-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value("access"));

        verify(refreshTokenService).validateJwtToken("cookie-refresh");
    }

    @Test
    void refreshesWithTheCookieWhenTheBodyTokenIsAnEmptyPlaceholder() throws Exception {
        Session session = mock(Session.class);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                mock(SignPrincipal.class), null);
        AuthJwt authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh-2", 1800, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
        SignViews.Token token = token("access", "refresh-2");

        when(refreshTokenService.validateJwtToken("cookie-refresh")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("cookie-refresh")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("cookie-refresh", authentication))
                .thenReturn("refresh-2");
        when(authTokenService.genAuthJwt(authentication, "refresh-2")).thenReturn(authJwt);
        when(signService.viewToken(authJwt, null)).thenReturn(token);

        mockMvc().perform(post(REFRESH_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": ""
                                }
                                """)
                        .cookie(new Cookie(RefreshTokenCookie.NAME, "cookie-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value("access"));

        verify(refreshTokenService).validateJwtToken("cookie-refresh");
    }

    @Test
    void rejectsRefreshWithoutBodyOrCookie() throws Exception {
        mockMvc().perform(post(REFRESH_PATH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REQUIRED"));

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void rejectsRefreshTokenSuppliedOnlyAsQueryParameter() throws Exception {
        mockMvc().perform(post(REFRESH_PATH)
                        .param("refresh_token", "refresh"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void rejectsBlankRefreshTokenInJsonBody() throws Exception {
        mockMvc().perform(post(REFRESH_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REQUIRED"));

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void clearsTheRefreshCookieWhenTheTokenIsInvalid() throws Exception {
        when(refreshTokenService.validateJwtToken("stale")).thenReturn(false);

        String setCookie = mockMvc().perform(post(REFRESH_PATH)
                        .cookie(new Cookie(RefreshTokenCookie.NAME, "stale")))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getHeader("Set-Cookie");

        assertThat(setCookie)
                .contains(RefreshTokenCookie.NAME + "=")
                .contains("Max-Age=0")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/");
    }

    @Test
    void terminatesTheSessionAndClearsTheCookieOnRefreshTokenReuse() throws Exception {
        Session session = mock(Session.class);
        SignPrincipal principal = mock(SignPrincipal.class);
        when(principal.getUserInfo()).thenReturn(user());
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(refreshTokenService.validateJwtToken("replayed")).thenReturn(true);
        when(refreshTokenService.resolveSessionId("replayed")).thenReturn("session-1");
        when(sessionManager.refresh("session-1")).thenReturn(session);
        when(session.getAuthentication()).thenReturn(authentication);
        when(refreshTokenService.rotateRefreshToken("replayed", authentication))
                .thenThrow(new RefreshTokenReuseException("session-1"));
        when(sessionManager.get("session-1")).thenReturn(session);

        String setCookie = mockMvc().perform(post(REFRESH_PATH)
                        .cookie(new Cookie(RefreshTokenCookie.NAME, "replayed")))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getHeader("Set-Cookie");

        verify(sessionManager).terminate("session-1", "user-1", "alice");
        assertThat(setCookie)
                .contains(RefreshTokenCookie.NAME + "=")
                .contains("Max-Age=0");
    }

    private SignController controller() {
        return new SignController(
                signService, sessionManager, authTokenService, refreshTokenService,
                refreshTokenCookie);
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(controller())
                .setControllerAdvice(new OAuthExceptionHandler("https://brainid.test/problems"))
                .build();
    }

    private static AuthJwkConfig refreshExpiresConfig() {
        AuthJwkConfig config = mock(AuthJwkConfig.class);
        when(config.getRefreshExpires()).thenReturn(86400);
        return config;
    }

    private static SignViews.Token token(String accessToken, String refreshToken) {
        return new SignViews.Token(
                0, "ticket", "Bearer", accessToken, refreshToken, 1800, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of(), null, null);
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        return user;
    }

    private static void assertClearedRefreshCookie(MockHttpServletResponse response) {
        String setCookie = response.getHeader("Set-Cookie");
        assertThat(setCookie)
                .contains(RefreshTokenCookie.NAME + "=")
                .contains("Max-Age=0")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/");
    }
}