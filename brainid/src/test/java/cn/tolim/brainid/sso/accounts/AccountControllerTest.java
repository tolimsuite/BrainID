package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import cn.tolim.brainid.sso.interactive.SignViews;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountControllerTest {

    private final AccountSelectionService accountSelectionService =
            mock(AccountSelectionService.class);
    private final DeviceIdentifier deviceIdentifier = mock(DeviceIdentifier.class);
    private final SignService signService = mock(SignService.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final AccountController controller = new AccountController(
            accountSelectionService, deviceIdentifier, signService, authTokenService);

    @Test
    void listMarksTheAccountThatOwnsTheHttpSession() {
        when(deviceIdentifier.resolve(any(), any())).thenReturn("device-a");
        DeviceAccount active = new DeviceAccount(
                "session-1", "user-1", "alice", "Alice", "inst-1", 1L);
        DeviceAccount other = new DeviceAccount(
                "session-2", "user-2", "bob", "Bob", "inst-1", 2L);
        when(accountSelectionService.accounts("device-a")).thenReturn(List.of(active, other));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sessionWith("session-1", "user-1", "alice"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        SignViews.Envelope<AccountViews.Accounts> result =
                controller.accounts(request, response);

        assertThat(result.code()).isZero();
        assertThat(result.data().accounts()).hasSize(2);
        assertThat(result.data().accounts().get(0).active()).isTrue();
        assertThat(result.data().accounts().get(1).active()).isFalse();
    }

    @Test
    void switchReplacesTheHttpSessionAuthenticationAndReturnsAToken() {
        when(deviceIdentifier.resolve(any(), any())).thenReturn("device-a");
        Session target = session("session-2", "user-2", "bob");
        when(accountSelectionService.switchTo(eq("device-a"), eq("session-2"), any()))
                .thenReturn(target);
        AuthJwt token = new AuthJwt("ticket", "Bearer", "access", "refresh", 60, null,
                "id", "name", "bob", "Bob", "bob@example.test", "inst-1", "BrainID", 0, List.of());
        when(authTokenService.genAuthJwt(target.getAuthentication())).thenReturn(token);
        SignViews.Token view = new SignViews.Token(0, "ticket", "Bearer", "access", "refresh",
                60, null, "id", "name", "bob", "Bob", "bob@example.test", "inst-1", "BrainID",
                0, List.of(), null, null);
        when(signService.viewToken(token, null)).thenReturn(view);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(sessionWith("session-1", "user-1", "alice"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        SignViews.Envelope<SignViews.Token> result = controller.switchAccount(
                new AccountViews.SwitchRequest("session-2"), request, response);

        assertThat(result.data()).isSameAs(view);
        assertThat(request.getSession().getAttribute(WebConstants.AUTHENTICATION))
                .isSameAs(target.getAuthentication());
    }

    @Test
    void removeInvalidatesTheHttpSessionWhenTheActiveAccountIsRemoved() {
        when(deviceIdentifier.resolve(any(), any())).thenReturn("device-a");
        MockHttpSession session = sessionWith("session-1", "user-1", "alice");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        SignViews.Envelope<Void> result = controller.remove(
                new AccountViews.RemoveRequest("session-1"), request, response);

        assertThat(result.code()).isZero();
        assertThat(session.isInvalid()).isTrue();
        verify(accountSelectionService).remove(eq("device-a"), eq("session-1"), any());
    }

    private static MockHttpSession sessionWith(String sessionId, String userId, String username) {
        MockHttpSession httpSession = new MockHttpSession();
        httpSession.setAttribute(WebConstants.AUTHENTICATION,
                session(sessionId, userId, username).getAuthentication());
        return httpSession;
    }

    private static Session session(String sessionId, String userId, String username) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(userId);
        userInfo.setUsername(username);
        userInfo.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId(sessionId);
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(principal, "", List.of());
        return new Session(sessionId, authentication);
    }
}