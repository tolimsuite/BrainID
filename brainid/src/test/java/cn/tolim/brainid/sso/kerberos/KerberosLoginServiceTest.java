package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

class KerberosLoginServiceTest {

    private static final byte[] TOKEN = "spnego-token".getBytes(StandardCharsets.UTF_8);

    private final FakeValidator validator = new FakeValidator();
    private final FakeDirectory directory = new FakeDirectory();
    private final NormalAuthenticationProvider provider =
            mock(NormalAuthenticationProvider.class);
    private final LoginCompletionService completionService =
            mock(LoginCompletionService.class);

    @Test
    void createsAnOnlineTicketForAnActiveUser() {
        UserInfo user = activeUser("tenant-1");
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(provider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);

        Authentication authentication =
                service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN);

        assertThat(authentication).isSameAs(ticket);
        ArgumentCaptor<LoginCredential> credential =
                ArgumentCaptor.forClass(LoginCredential.class);
        verify(provider).createOnlineTicket(credential.capture(), eq(user));
        assertThat(credential.getValue().getUsername()).isEqualTo("alice");
        assertThat(credential.getValue().getAuthType())
                .isEqualTo(AbstractAuthenticationProvider.AuthType.TRUSTED);
        verify(completionService).enforceRisk(user);
        verify(completionService).recordLogin(user, ticket, ConstsLoginType.KERBEROS, "kerberos");
    }

    @Test
    void recordsTheLoginOnlyAfterTheTicketIsIssued() {
        UserInfo user = activeUser("tenant-1");
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(provider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);

        service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN);

        InOrder order = inOrder(completionService, provider);
        order.verify(completionService).enforceRisk(user);
        order.verify(provider).createOnlineTicket(any(LoginCredential.class), eq(user));
        order.verify(completionService).recordLogin(user, ticket, ConstsLoginType.KERBEROS,
                "kerberos");
    }

    @Test
    void skipsTheTicketAndTheLoginRecordWhenRiskBlocksTheSignIn() {
        UserInfo user = activeUser("tenant-1");
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(completionService).enforceRisk(user);

        assertThatThrownBy(() -> service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RISK_BLOCKED"));
        verify(completionService, never()).recordLogin(any(), any(), any(), any());
        verifyNoInteractions(provider);
    }

    @Test
    void usesTheOnlyAccountWhenNoTenantIsConfigured() {
        UserInfo user = activeUser("tenant-1");
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        when(provider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket(user));

        service(properties("", "EXAMPLE.TEST")).authenticate(TOKEN);

        verify(provider).createOnlineTicket(any(LoginCredential.class), eq(user));
    }

    @Test
    void rejectsRealmsThatAreNotAllowed() {
        validator.result = new KerberosPrincipalName("alice", "OTHER.TEST");

        assertThatThrownBy(() -> service(properties("", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("realm");
        verifyNoInteractions(provider, completionService);
    }

    @Test
    void rejectsUnknownAccounts() {
        validator.result = new KerberosPrincipalName("nobody", "EXAMPLE.TEST");

        assertThatThrownBy(() -> service(properties("", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("No BrainID account");
        verifyNoInteractions(provider, completionService);
    }

    @Test
    void rejectsAccountsOutsideTheConfiguredTenant() {
        directory.users.put("alice", List.of(activeUser("tenant-2")));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");

        assertThatThrownBy(() -> service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("configured tenant");
        verifyNoInteractions(provider, completionService);
    }

    @Test
    void rejectsAccountsThatMatchSeveralTenants() {
        directory.users.put("alice", List.of(activeUser("tenant-1"), activeUser("tenant-2")));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");

        assertThatThrownBy(() -> service(properties("", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("several BrainID accounts");
        verifyNoInteractions(provider, completionService);
    }

    @Test
    void rejectsLockedAccounts() {
        UserInfo user = activeUser("tenant-1");
        user.setIsLocked(ConstsStatus.LOCK);
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");

        assertThatThrownBy(() -> service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("locked");
        verifyNoInteractions(provider, completionService);
    }

    @Test
    void rejectsInactiveAccounts() {
        UserInfo user = activeUser("tenant-1");
        user.setStatus(ConstsStatus.INACTIVE);
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");

        assertThatThrownBy(() -> service(properties("tenant-1", "EXAMPLE.TEST")).authenticate(TOKEN))
                .isInstanceOf(KerberosLoginException.class)
                .hasMessageContaining("not active");
        verifyNoInteractions(provider, completionService);
    }

    private KerberosLoginService service(KerberosProperties properties) {
        return new KerberosLoginService(properties, validator, directory, provider,
                completionService);
    }

    private static KerberosProperties properties(String defaultInstId, String... allowedRealms) {
        return new KerberosProperties(false, "", "", false, List.of(allowedRealms),
                defaultInstId, false);
    }

    static UserInfo activeUser(String instId) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId(instId);
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }

    static UsernamePasswordAuthenticationToken ticket(UserInfo user) {
        return new UsernamePasswordAuthenticationToken(
                new SignPrincipal(user), "PASSWORD", List.of());
    }

    static final class FakeValidator implements KerberosTokenValidator {

        private KerberosPrincipalName result;
        private RuntimeException failure;
        private int invocations;

        @Override
        public KerberosPrincipalName validate(byte[] token) {
            invocations++;
            if (failure != null) {
                throw failure;
            }
            return result;
        }

        int invocations() {
            return invocations;
        }
    }

    static final class FakeDirectory implements KerberosUserDirectory {

        private final Map<String, List<UserInfo>> users = new HashMap<>();

        @Override
        public List<UserInfo> findByAccount(String account) {
            return users.getOrDefault(account, List.of());
        }
    }
}