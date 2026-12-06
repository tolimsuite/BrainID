package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import cn.tolim.brainid.sso.interactive.SignViews;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PasswordlessSessionServiceTest {

    private final NormalAuthenticationProvider authenticationProvider =
            mock(NormalAuthenticationProvider.class);
    private final RecordingAuditor auditor = new RecordingAuditor();
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final SignService signService = mock(SignService.class);
    private final LoginCompletionService loginCompletionService =
            mock(LoginCompletionService.class);
    private final PasswordlessSessionService service = new PasswordlessSessionService(
            authenticationProvider, auditor, authTokenService, signService,
            loginCompletionService);

    @Test
    void establishesAnOnlineTicketForAnActiveUser() {
        UserInfo user = activeUser();
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);

        Authentication authentication = service.establish(user);

        assertThat(authentication).isSameAs(ticket);
        ArgumentCaptor<LoginCredential> credential =
                ArgumentCaptor.forClass(LoginCredential.class);
        verify(authenticationProvider).createOnlineTicket(credential.capture(), eq(user));
        assertThat(credential.getValue().getUsername()).isEqualTo("alice");
        assertThat(credential.getValue().getAuthType())
                .isEqualTo(AbstractAuthenticationProvider.AuthType.TRUSTED);
        assertThat(credential.getValue().isRequireMfa()).isTrue();
        assertThat(auditor.recorded()).containsExactly(user);
        InOrder order = inOrder(loginCompletionService, authenticationProvider);
        order.verify(loginCompletionService).enforceRisk(user);
        order.verify(authenticationProvider).createOnlineTicket(any(LoginCredential.class),
                eq(user));
        order.verify(loginCompletionService).registerAccount(ticket);
    }

    @Test
    void rejectsASignInBlockedByRiskWithoutCreatingASession() {
        UserInfo user = activeUser();
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(loginCompletionService).enforceRisk(user);

        assertThatThrownBy(() -> service.establish(user))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("blocked");
        verify(authenticationProvider, never()).createOnlineTicket(any(LoginCredential.class),
                any(UserInfo.class));
        verify(loginCompletionService, never()).registerAccount(any());
        assertThat(auditor.recorded()).isEmpty();
    }

    @Test
    void rejectsALockedUserWithoutCreatingASession() {
        UserInfo user = activeUser();
        user.setIsLocked(ConstsStatus.LOCK);

        assertThatThrownBy(() -> service.establish(user))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("locked");
        verifyNoInteractions(authenticationProvider, loginCompletionService);
        assertThat(auditor.recorded()).isEmpty();
    }

    @Test
    void rejectsAnInactiveUserWithoutCreatingASession() {
        UserInfo user = activeUser();
        user.setStatus(ConstsStatus.INACTIVE);

        assertThatThrownBy(() -> service.establish(user))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not active");
        verifyNoInteractions(authenticationProvider, loginCompletionService);
        assertThat(auditor.recorded()).isEmpty();
    }

    @Test
    void returnsTheSessionTokenForANewlyEstablishedSession() {
        UserInfo user = activeUser();
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);
        AuthJwt authJwt = new AuthJwt("ticket", "Bearer", "access", "refresh", 60, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
        when(authTokenService.genAuthJwt(ticket)).thenReturn(authJwt);
        SignViews.Token view = new SignViews.Token(0, "ticket", "Bearer", "access",
                "refresh", 60, null, "user-1", "alice", "alice", "Alice",
                "alice@example.test", "inst-1", "BrainID", 0, List.of(), "org-1", "Org");
        when(signService.viewToken(authJwt, "org-1")).thenReturn(view);

        SignViews.Token result = service.establishAndView(user);

        assertThat(result).isSameAs(view);
    }

    static UserInfo activeUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setEmail("alice@example.test");
        user.setDisplayName("Alice");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }

    static UsernamePasswordAuthenticationToken ticket(UserInfo user) {
        return new UsernamePasswordAuthenticationToken(
                new SignPrincipal(user), "PASSWORD", List.of());
    }

    private static final class RecordingAuditor implements PasswordlessLoginAuditor {

        private final List<UserInfo> users = new ArrayList<>();

        @Override
        public void recordSignIn(UserInfo user) {
            users.add(user);
        }

        List<UserInfo> recorded() {
            return List.copyOf(users);
        }
    }
}