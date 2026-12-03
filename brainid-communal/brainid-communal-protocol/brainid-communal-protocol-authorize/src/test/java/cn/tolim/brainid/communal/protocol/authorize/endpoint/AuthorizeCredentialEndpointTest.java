package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizeCredentialEndpointTest {

    @BeforeEach
    void configurePasswordReciprocal() {
        PasswordReciprocal.setReciprocalKey("01234567890123456789012345678901");
    }

    @Test
    void doesNotReturnRelatedPasswordFromGet() {
        String secret = "system-generated-secret";
        Apps app = new Apps();
        app.setId("app-1");
        app.setAppName("Example");
        app.setInstId("inst-1");
        Accounts stored = new Accounts("user-1", "app-1", secret);
        stored.setId("account-1");
        stored.setUsername("alice");
        stored.setRelatedUsername("system-user");
        stored.setDisplayName("Alice");
        stored.setAppName("Example");

        AuthorizeCredentialEndpoint endpoint = new AuthorizeCredentialEndpoint() {
            @Override
            protected Apps getApp(String id, UserInfo userInfo) {
                return app;
            }

            @Override
            protected Accounts getAccounts(Apps resolvedApp, UserInfo userInfo) {
                return stored;
            }
        };
        endpoint.applicationAccessGuard = ApplicationAccessGuard.disabled();

        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");

        Message<Accounts> response = endpoint.get("app-1", user);
        Accounts view = response.getData();

        assertThat(view.getRelatedPassword()).isNull();
        assertThat(view.getRelatedUsername()).isEqualTo("system-user");
        assertThat(view.getUsername()).isEqualTo("alice");
        assertThat(view.getAppName()).isEqualTo("Example");
        assertThat(view.toString()).doesNotContain(secret);
        assertThat(stored.getRelatedPassword()).isEqualTo(secret);
    }

    @Test
    void rejectsCredentialFromAnotherInstitutionOrUser() {
        Apps app = app();
        AccountsService accountsService = mock(AccountsService.class);
        when(accountsService.get("account-1", "inst-1")).thenReturn(null);
        AuthorizeCredentialEndpoint endpoint = endpoint(app);
        endpoint.accountsService = accountsService;
        Accounts request = credential();

        assertThatThrownBy(() -> endpoint.update(request, user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(accountsService, never()).update(any(Accounts.class));

        Accounts otherUser = new Accounts("other-user", "app-1");
        otherUser.setInstId("inst-1");
        when(accountsService.get("account-1", "inst-1")).thenReturn(otherUser);

        assertThatThrownBy(() -> endpoint.update(request, user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(accountsService, never()).update(any(Accounts.class));
    }

    @Test
    void rejectsApplicationThatDoesNotResolveForCurrentInstitution() {
        AuthorizeCredentialEndpoint endpoint = new AuthorizeCredentialEndpoint() {
            @Override
            protected Apps getApp(String id, UserInfo userInfo) {
                return null;
            }
        };

        assertThatThrownBy(() -> endpoint.update(credential(), user()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updatesOnlyCredentialOwnedByCurrentUserAndApplication() {
        Apps app = app();
        Accounts existing = new Accounts("user-1", "app-1");
        existing.setId("account-1");
        existing.setInstId("inst-1");
        existing.setStatus(1);
        AccountsService accountsService = mock(AccountsService.class);
        when(accountsService.get("account-1", "inst-1")).thenReturn(existing);
        when(accountsService.update(existing)).thenReturn(true);
        AuthorizeCredentialEndpoint endpoint = endpoint(app);
        endpoint.applicationAccessGuard = ApplicationAccessGuard.disabled();
        endpoint.accountsService = accountsService;
        Accounts request = credential();
        request.setUserId("attacker");
        request.setStatus(0);

        assertThat(endpoint.update(request, user()).getCode()).isEqualTo(Message.SUCCESS);

        ArgumentCaptor<Accounts> updated = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).update(updated.capture());
        assertThat(updated.getValue().getUserId()).isEqualTo("user-1");
        assertThat(updated.getValue().getAppId()).isEqualTo("app-1");
        assertThat(updated.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(updated.getValue().getStatus()).isEqualTo(1);
    }

    @Test
    void rejectsCredentialWhenApplicationAccessIsDenied() {
        ApplicationAccessGuard guard = mock(ApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        AuthorizeCredentialEndpoint endpoint = new AuthorizeCredentialEndpoint() {
            @Override
            protected Apps getApp(String id, UserInfo userInfo) {
                return app();
            }

            @Override
            protected Accounts getAccounts(Apps resolvedApp, UserInfo userInfo) {
                throw new AssertionError("Account must not be read after access denial.");
            }
        };
        endpoint.applicationAccessGuard = guard;

        assertThatThrownBy(() -> endpoint.get("app-1", user()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsCredentialUpdateWhenApplicationAccessIsDenied() {
        ApplicationAccessGuard guard = mock(ApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        AccountsService accountsService = mock(AccountsService.class);
        AuthorizeCredentialEndpoint endpoint = endpoint(app());
        endpoint.applicationAccessGuard = guard;
        endpoint.accountsService = accountsService;

        assertThatThrownBy(() -> endpoint.update(credential(), user()))
                .isInstanceOf(AccessDeniedException.class);
        verify(accountsService, never()).get(any(String.class), any(String.class));
        verify(accountsService, never()).update(any(Accounts.class));
    }

    private AuthorizeCredentialEndpoint endpoint(Apps app) {
        return new AuthorizeCredentialEndpoint() {
            @Override
            protected Apps getApp(String id, UserInfo userInfo) {
                return app;
            }
        };
    }

    private Apps app() {
        Apps app = new Apps();
        app.setId("app-1");
        app.setAppName("Example");
        app.setInstId("inst-1");
        return app;
    }

    private Accounts credential() {
        Accounts account = new Accounts();
        account.setId("account-1");
        account.setAppId("app-1");
        account.setRelatedUsername("system-user");
        account.setRelatedPassword("new-secret");
        return account;
    }

    private UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }
}
