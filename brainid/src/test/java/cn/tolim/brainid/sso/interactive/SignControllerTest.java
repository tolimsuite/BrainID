package cn.tolim.brainid.sso.interactive;

import java.text.ParseException;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthRefreshTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SignControllerTest {

    private final SignService signService = mock(SignService.class);
    private final SessionManager sessionManager = mock(SessionManager.class);
    private final SignController controller = new SignController(
            signService,
            sessionManager,
            mock(AuthTokenService.class),
            mock(AuthRefreshTokenService.class));

    @Test
    void logoutWithoutSessionSucceedsAndStillClearsRememberMeCookie() throws ParseException {
        MockHttpServletRequest request = new MockHttpServletRequest();

        SignViews.Envelope<Void> result = controller.logout(request);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isNull();
        verifyNoInteractions(sessionManager);
        verify(signService).clearRememberMe(null);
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

        SignViews.Envelope<Void> result = controller.logout(request);

        assertThat(result.code()).isZero();
        assertThat(session.isInvalid()).isTrue();
        verify(sessionManager).terminate("session-1", "user-1", "alice");
        verify(signService).clearRememberMe(user);
    }
}
