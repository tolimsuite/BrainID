package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.event.AuditActor;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AccountSelectionServiceTest {

    private static final AuditActor ACTOR = new AuditActor("actor-id", "actor", "inst-1");

    private DeviceAccountStore accountStore;
    private DeviceIdentifier deviceIdentifier;
    private SessionManager sessionManager;
    private AuditEventPublisher auditEventPublisher;
    private AccountSelectionService service;

    @BeforeEach
    void setUp() {
        accountStore = mock(DeviceAccountStore.class);
        deviceIdentifier = mock(DeviceIdentifier.class);
        sessionManager = mock(SessionManager.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new AccountSelectionService(
                accountStore, deviceIdentifier, sessionManager, auditEventPublisher);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(
                new MockHttpServletRequest(), new MockHttpServletResponse()));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void registerIgnoresAuthenticationsWithoutAnInteractiveSession() {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken("alice", null);

        service.register(authentication);

        verifyNoInteractions(accountStore, deviceIdentifier);
    }

    @Test
    void registerStoresTheAccountForTheCurrentBrowser() {
        Authentication authentication = authentication("session-1", "user-1", "alice");
        when(deviceIdentifier.resolve(any(), any())).thenReturn("device-a");

        service.register(authentication);

        ArgumentCaptor<DeviceAccount> account = ArgumentCaptor.forClass(DeviceAccount.class);
        verify(accountStore).save(eq("device-a"), account.capture());
        assertThat(account.getValue().sessionId()).isEqualTo("session-1");
        assertThat(account.getValue().userId()).isEqualTo("user-1");
        assertThat(account.getValue().username()).isEqualTo("alice");
        assertThat(account.getValue().instId()).isEqualTo("inst-1");
    }

    @Test
    void accountsDropEntriesWhoseSessionAlreadyEnded() {
        DeviceAccount alive = account("session-1", "user-1", "alice");
        DeviceAccount ended = account("session-2", "user-2", "bob");
        when(accountStore.accounts("device-a")).thenReturn(List.of(alive, ended));
        when(sessionManager.get("session-1")).thenReturn(session("session-1", "user-1", "alice"));
        when(sessionManager.get("session-2")).thenReturn(null);

        List<DeviceAccount> accounts = service.accounts("device-a");

        assertThat(accounts).containsExactly(alive);
        verify(accountStore).remove("device-a", "session-2");
    }

    @Test
    void accountsKeepSeparateBrowsersApart() {
        when(accountStore.accounts("device-b")).thenReturn(List.of());

        assertThat(service.accounts("device-b")).isEmpty();
        verify(accountStore).accounts("device-b");
    }

    @Test
    void switchRejectsAnAccountThatDoesNotBelongToTheBrowser() {
        when(accountStore.find("device-b", "session-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.switchTo("device-b", "session-1", ACTOR))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("does not belong to the current browser");

        verifyNoInteractions(sessionManager, auditEventPublisher);
    }

    @Test
    void switchDropsAnAccountWhoseSessionExpired() {
        DeviceAccount account = account("session-1", "user-1", "alice");
        when(accountStore.find("device-a", "session-1")).thenReturn(Optional.of(account));
        when(sessionManager.get("session-1")).thenReturn(null);

        assertThatThrownBy(() -> service.switchTo("device-a", "session-1", ACTOR))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("expired");

        verify(accountStore).remove("device-a", "session-1");
        verifyNoInteractions(auditEventPublisher);
    }

    @Test
    void switchReturnsTheTargetSessionAndIsAudited() {
        DeviceAccount account = account("session-2", "user-2", "bob");
        Session target = session("session-2", "user-2", "bob");
        when(accountStore.find("device-a", "session-2")).thenReturn(Optional.of(account));
        when(sessionManager.get("session-2")).thenReturn(target);

        Session switched = service.switchTo("device-a", "session-2", ACTOR);

        assertThat(switched).isSameAs(target);
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("actor-id"),
                eq("actor"), eq("SESSION_ACCOUNT_SWITCHED"), eq("session"), eq("user-2"),
                anyMap());
    }

    @Test
    void removeEndsTheSessionOfTheSelectedAccount() {
        DeviceAccount account = account("session-2", "user-2", "bob");
        when(accountStore.find("device-a", "session-2")).thenReturn(Optional.of(account));

        service.remove("device-a", "session-2", ACTOR);

        verify(sessionManager).terminate("session-2", "user-2", "bob");
        verify(accountStore).remove("device-a", "session-2");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("actor-id"),
                eq("actor"), eq("SESSION_ACCOUNT_REMOVED"), eq("session"), eq("user-2"),
                payload.capture());
        assertThat(payload.getValue()).containsEntry("accountUsername", "bob");
    }

    @Test
    void forgetRemovesTheActiveAccountWithoutAudit() {
        when(deviceIdentifier.readExisting(any())).thenReturn("device-a");

        service.forget(new MockHttpServletRequest(),
                authentication("session-1", "user-1", "alice"));

        verify(accountStore).remove("device-a", "session-1");
        verifyNoInteractions(auditEventPublisher);
    }

    @Test
    void forgetDoesNothingWithoutADeviceCookie() {
        when(deviceIdentifier.readExisting(any())).thenReturn(null);

        service.forget(new MockHttpServletRequest(),
                authentication("session-1", "user-1", "alice"));

        verify(accountStore, never()).remove(anyString(), anyString());
    }

    static Session session(String sessionId, String userId, String username) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(userId);
        userInfo.setUsername(username);
        userInfo.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId(sessionId);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, "", List.of());
        return new Session(sessionId, authentication);
    }

    private static Authentication authentication(String sessionId, String userId,
                                                String username) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(userId);
        userInfo.setUsername(username);
        userInfo.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId(sessionId);
        return new UsernamePasswordAuthenticationToken(principal, "", List.of());
    }

    private static DeviceAccount account(String sessionId, String userId, String username) {
        return new DeviceAccount(sessionId, userId, username, username, "inst-1", 1L);
    }
}