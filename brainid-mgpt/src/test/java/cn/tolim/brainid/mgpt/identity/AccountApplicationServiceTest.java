package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountApplicationServiceTest {

    private AccountsService accountsService;
    private PasswordReciprocal passwordReciprocal;
    private AccountApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        accountsService = mock(AccountsService.class);
        passwordReciprocal = mock(PasswordReciprocal.class);
        AdminDtoMapper dtoMapper = new AdminDtoMapper(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build());
        service = new AccountApplicationService(
                accountsService,
                mock(HistorySystemLogsService.class),
                dtoMapper,
                passwordReciprocal);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void accountDetailDoesNotExposeDecipherableRelatedPassword() {
        Accounts account = new Accounts();
        account.setId("account-1");
        account.setInstId("inst-1");
        account.setRelatedPassword("cipher-text");
        when(accountsService.get("account-1", "inst-1")).thenReturn(account);

        AccountView view = service.get("account-1", currentUser);

        assertThat(view.relatedPassword()).isEqualTo("********");
        verify(passwordReciprocal, never()).decoder(any());
    }

    @Test
    void accountUpdateWithoutPasswordKeepsStoredCredential() {
        Accounts existing = new Accounts();
        existing.setId("account-1");
        existing.setInstId("inst-1");
        existing.setRelatedPassword("cipher-text");
        when(accountsService.get("account-1", "inst-1")).thenReturn(existing);
        when(accountsService.update(any(Accounts.class))).thenReturn(true);

        service.update(accountView("account-1", null), currentUser);

        ArgumentCaptor<Accounts> captor = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).update(captor.capture());
        assertThat(captor.getValue().getRelatedPassword()).isEqualTo("cipher-text");
        verify(passwordReciprocal, never()).encode(any());
    }

    @Test
    void accountUpdateIgnoresMaskedCredentialPlaceholder() {
        Accounts existing = new Accounts();
        existing.setId("account-1");
        existing.setInstId("inst-1");
        existing.setRelatedPassword("cipher-text");
        when(accountsService.get("account-1", "inst-1")).thenReturn(existing);
        when(accountsService.update(any(Accounts.class))).thenReturn(true);

        service.update(accountView("account-1", "********"), currentUser);

        ArgumentCaptor<Accounts> captor = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).update(captor.capture());
        assertThat(captor.getValue().getRelatedPassword()).isEqualTo("cipher-text");
        verify(passwordReciprocal, never()).encode(any());
    }

    @Test
    void accountUpdateWithoutStatusKeepsExistingStatus() {
        Accounts existing = new Accounts();
        existing.setId("account-1");
        existing.setInstId("inst-1");
        existing.setStatus(1);
        when(accountsService.get("account-1", "inst-1")).thenReturn(existing);
        when(accountsService.update(any(Accounts.class))).thenReturn(true);

        service.update(accountView("account-1", null, null), currentUser);

        ArgumentCaptor<Accounts> captor = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).update(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
    }

    @Test
    void accountCreateDoesNotEncodeMissingPassword() {
        when(accountsService.insert(any(Accounts.class))).thenReturn(true);

        service.create(accountView("client-supplied-id", null), currentUser);

        ArgumentCaptor<Accounts> captor = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).insert(captor.capture());
        assertThat(captor.getValue().getId())
                .isNotBlank()
                .isNotEqualTo("client-supplied-id");
        verify(passwordReciprocal, never()).encode(any());
    }

    @Test
    void accountCreateDefaultsStatusToActive() {
        when(accountsService.insert(any(Accounts.class))).thenReturn(true);

        service.create(accountView("client-supplied-id", null, null), currentUser);

        ArgumentCaptor<Accounts> captor = ArgumentCaptor.forClass(Accounts.class);
        verify(accountsService).insert(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
    }

    @Test
    void crossTenantAccountReadIsRejected() {
        when(accountsService.get("account-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("account-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Account was not found");
    }

    @Test
    void crossTenantAccountStatusUpdateIsRejected() {
        when(accountsService.get("account-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.updateStatus(
                new AccountQuery("account-1", null, null, null, null,
                        null, 0, null, null, null, null, null, null),
                currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Account was not found");
        verify(accountsService, never()).updateStatus(any(Accounts.class));
    }

    private static AccountView accountView(String id, String relatedPassword) {
        return accountView(id, relatedPassword, 1);
    }

    private static AccountView accountView(String id, String relatedPassword,
                                           Integer status) {
        return new AccountView(
                id, "user-1", "alice", "Alice", "app-1", "Portal",
                "alice@app", relatedPassword, "manual", null, null,
                status, "inst-1", "BrainID", null);
    }
}
