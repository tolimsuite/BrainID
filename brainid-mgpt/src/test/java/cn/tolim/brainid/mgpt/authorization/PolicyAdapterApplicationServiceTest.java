package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.PolicyAdapter;
import cn.tolim.brainid.communal.data.authorization.PolicyAdapterRepository;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PolicyAdapterApplicationServiceTest {

    private PolicyAdapterRepository policyAdapterRepository;
    private AuditEventPublisher auditEventPublisher;
    private PolicyAdapterApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        policyAdapterRepository = mock(PolicyAdapterRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new PolicyAdapterApplicationService(policyAdapterRepository,
                auditEventPublisher);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createRejectsTablesOutsideTheAllowedList() {
        assertThatThrownBy(() -> service.create(new PolicyAdapterViews.PolicyAdapterRequest(
                "policy", "database", "brainid_userinfo", null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_ADAPTER_TABLE_INVALID");
                    assertThat(exception.getMessage()).contains("brainid_policy");
                });
        verifyNoInteractions(policyAdapterRepository, auditEventPublisher);
    }

    @Test
    void createRejectsTablesWithoutTheBrainidPrefix() {
        assertThatThrownBy(() -> service.create(new PolicyAdapterViews.PolicyAdapterRequest(
                "policy", "database", "public.brainid_policy", null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_TABLE_INVALID"));
        verifyNoInteractions(policyAdapterRepository, auditEventPublisher);
    }

    @Test
    void createRejectsUnsupportedAdapterTypes() {
        assertThatThrownBy(() -> service.create(new PolicyAdapterViews.PolicyAdapterRequest(
                "policy", "file", "brainid_policy", null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_TYPE_INVALID"));
        verifyNoInteractions(policyAdapterRepository, auditEventPublisher);
    }

    @Test
    void createStoresTheNormalizedTargetAndPublishesAudit() {
        when(policyAdapterRepository.insert("inst-1", "policy", "database", "brainid_policy", 1,
                "admin-1")).thenReturn(adapter("adapter-1"));

        PolicyAdapterViews.PolicyAdapterView created = service.create(
                new PolicyAdapterViews.PolicyAdapterRequest(" policy ", " Database ",
                        " brainid_policy ", null), currentUser);

        assertThat(created.id()).isEqualTo("adapter-1");
        assertThat(created.type()).isEqualTo("database");
        assertThat(created.tableName()).isEqualTo("brainid_policy");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("POLICY_ADAPTER_CREATED"), eq("policy_adapter"),
                eq("adapter-1"), anyMap());
    }

    @Test
    void adapterLookupIsScopedToTheCurrentInstitution() {
        when(policyAdapterRepository.findById("inst-1", "adapter-1")).thenReturn(null);

        assertThatThrownBy(() -> service.adapter("adapter-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_NOT_FOUND"));
    }

    @Test
    void updateRejectsAnUnknownAdapterWithoutTouchingTheRepository() {
        when(policyAdapterRepository.findById("inst-1", "adapter-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update("adapter-1",
                new PolicyAdapterViews.PolicyAdapterRequest("policy", "database",
                        "brainid_policy", 1), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_NOT_FOUND"));
        verify(policyAdapterRepository, never()).update(eq("inst-1"), eq("adapter-1"),
                eq("policy"), eq("database"), eq("brainid_policy"), eq(1));
        verifyNoInteractions(auditEventPublisher);
    }

    @Test
    void deleteRemovesTheAdapterWithinTheInstitution() {
        when(policyAdapterRepository.findById("inst-1", "adapter-1"))
                .thenReturn(adapter("adapter-1"));
        when(policyAdapterRepository.delete("inst-1", "adapter-1")).thenReturn(true);

        service.delete("adapter-1", currentUser);

        verify(policyAdapterRepository).delete("inst-1", "adapter-1");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("POLICY_ADAPTER_DELETED"), eq("policy_adapter"),
                eq("adapter-1"), anyMap());
    }

    private static PolicyAdapter adapter(String id) {
        return new PolicyAdapter(id, "inst-1", "policy", "database", "brainid_policy", 1,
                "admin-1", Instant.EPOCH);
    }
}