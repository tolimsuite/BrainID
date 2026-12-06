package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyRecord;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyStore;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SessionPolicyApplicationServiceTest {

    private SessionPolicyStore policyStore;
    private SessionPolicyProvider policyProvider;
    private SessionPolicyApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        policyStore = mock(SessionPolicyStore.class);
        policyProvider = mock(SessionPolicyProvider.class);
        service = new SessionPolicyApplicationService(policyStore, policyProvider);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createRejectsASecondPolicyForTheSameInstitution() {
        when(policyStore.existsForInst("inst-1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(5, 300, 3600), currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");

        verify(policyStore, never()).insert(anyString(), anyInt(), anyLong(), anyLong(),
                anyInt(), anyString());
    }

    @Test
    void createStoresAnActivePolicyForTheCurrentInstitution() {
        when(policyStore.insert(eq("inst-1"), eq(3), eq(600L), eq(7200L), eq(1), eq("admin")))
                .thenReturn(record(3, 600, 7200, 1));

        SessionViews.SessionPolicyView created = service.create(request(3, 600, 7200), currentUser);

        assertThat(created.maxConcurrent()).isEqualTo(3);
        assertThat(created.status()).isEqualTo(1);
        verify(policyProvider).invalidate("inst-1");
    }

    @Test
    void createRejectsAnIdleTimeoutLongerThanTheAbsoluteTimeout() {
        assertThatThrownBy(() -> service.create(request(3, 7200, 600), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("idle timeout");

        verifyNoInteractions(policyStore);
    }

    @Test
    void updateOfAPolicyFromAnotherInstitutionIsNotFound() {
        when(policyStore.update(eq("policy-1"), eq("inst-1"), anyInt(), anyLong(), anyLong(),
                anyInt(), anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.update("policy-1", request(3, 600, 7200), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Session policy was not found");

        verify(policyProvider, never()).invalidate(anyString());
    }

    @Test
    void updateReturnsTheRefreshedPolicy() {
        when(policyStore.update(eq("policy-1"), eq("inst-1"), anyInt(), anyLong(), anyLong(),
                anyInt(), anyString())).thenReturn(true);
        when(policyStore.findById("policy-1", "inst-1"))
                .thenReturn(Optional.of(record(8, 900, 5400, 1)));

        SessionViews.SessionPolicyView updated =
                service.update("policy-1", request(8, 900, 5400), currentUser);

        assertThat(updated.maxConcurrent()).isEqualTo(8);
        assertThat(updated.idleTimeoutSeconds()).isEqualTo(900);
        verify(policyProvider).invalidate("inst-1");
    }

    @Test
    void deleteRejectsAPolicyThatDoesNotBelongToTheCurrentInstitution() {
        when(policyStore.delete("policy-1", "inst-1")).thenReturn(false);

        assertThatThrownBy(() -> service.delete("policy-1", currentUser))
                .isInstanceOf(NotFoundException.class);

        verify(policyStore).delete("policy-1", "inst-1");
    }

    @Test
    void listReadsOnlyTheCurrentInstitution() {
        when(policyStore.page("inst-1", 0, 20))
                .thenReturn(List.of(record(2, 600, 3600, 1)));
        when(policyStore.count("inst-1")).thenReturn(1L);

        var page = service.list(null, null, currentUser);

        assertThat(page.rows()).hasSize(1);
        assertThat(page.records()).isEqualTo(1);
        ArgumentCaptor<String> instId = ArgumentCaptor.forClass(String.class);
        verify(policyStore).page(instId.capture(), anyInt(), anyInt());
        verify(policyStore).count(instId.capture());
        assertThat(instId.getAllValues()).containsOnly("inst-1");
    }

    private SessionViews.SessionPolicyRequest request(int maxConcurrent, int idleTimeout,
                                                      int absoluteTimeout) {
        return new SessionViews.SessionPolicyRequest(
                maxConcurrent, idleTimeout, absoluteTimeout, null);
    }

    private SessionPolicyRecord record(int maxConcurrent, long idleTimeout, long absoluteTimeout,
                                       int status) {
        return new SessionPolicyRecord("policy-1", "inst-1", maxConcurrent, idleTimeout,
                absoluteTimeout, status, "admin", Instant.EPOCH, null, null);
    }
}