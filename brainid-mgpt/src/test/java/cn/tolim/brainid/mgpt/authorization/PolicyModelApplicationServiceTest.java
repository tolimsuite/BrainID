package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyModel;
import cn.tolim.brainid.communal.data.authorization.PolicyModelRepository;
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

class PolicyModelApplicationServiceTest {

    private static final String SUPPORTED_MODEL = """
            [request_definition]
            r = sub, obj, act

            [policy_definition]
            p = sub, obj, act

            [policy_effect]
            e = some(where (p.eft == allow))

            [matchers]
            m = r.sub == p.sub && r.obj == p.obj && r.act == p.act
            """;

    private PolicyModelRepository policyModelRepository;
    private PolicyEngine policyEngine;
    private AuditEventPublisher auditEventPublisher;
    private PolicyModelApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        policyModelRepository = mock(PolicyModelRepository.class);
        policyEngine = mock(PolicyEngine.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new PolicyModelApplicationService(policyModelRepository, policyEngine,
                auditEventPublisher);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createRejectsAModelTextOutsideTheSupportedSubset() {
        assertThatThrownBy(() -> service.create(
                new PolicyModelViews.PolicyModelRequest("default", "not a model", null, null),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_MODEL_INVALID");
                    assertThat(exception.getMessage())
                            .contains("Policy model content must follow a section header");
                });
        verifyNoInteractions(policyModelRepository, policyEngine, auditEventPublisher);
    }

    @Test
    void createRejectsASecondDefaultModel() {
        when(policyModelRepository.findDefault("inst-1"))
                .thenReturn(model("model-9", true, SUPPORTED_MODEL));

        assertThatThrownBy(() -> service.create(
                new PolicyModelViews.PolicyModelRequest("default", SUPPORTED_MODEL, 1, true),
                currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_MODEL_DEFAULT_CONFLICT");
                    assertThat(exception.getMessage()).contains("model-9");
                });
        verify(policyModelRepository, never()).insert(eq("inst-1"), eq("default"),
                eq(SUPPORTED_MODEL), eq(1), eq(true), eq("admin-1"));
        verifyNoInteractions(policyEngine, auditEventPublisher);
    }

    @Test
    void createStoresTheValidatedModelAndPublishesAudit() {
        when(policyModelRepository.insert("inst-1", "default", SUPPORTED_MODEL, 1, true,
                "admin-1")).thenReturn(model("model-1", true, SUPPORTED_MODEL));

        PolicyModelViews.PolicyModelView created = service.create(
                new PolicyModelViews.PolicyModelRequest(" default ", SUPPORTED_MODEL, null, true),
                currentUser);

        assertThat(created.id()).isEqualTo("model-1");
        assertThat(created.name()).isEqualTo("model-1");
        assertThat(created.isDefault()).isTrue();
        assertThat(created.status()).isEqualTo(1);
        verify(policyEngine).invalidate("inst-1");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("POLICY_MODEL_CREATED"), eq("policy_model"), eq("model-1"),
                anyMap());
    }

    @Test
    void modelLookupIsScopedToTheCurrentInstitution() {
        when(policyModelRepository.findById("inst-1", "model-1")).thenReturn(null);

        assertThatThrownBy(() -> service.model("model-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_MODEL_NOT_FOUND"));
    }

    @Test
    void updateRejectsAnUnknownModelWithoutTouchingTheRepository() {
        when(policyModelRepository.findById("inst-1", "model-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update("model-1",
                new PolicyModelViews.PolicyModelRequest("renamed", SUPPORTED_MODEL, 1, false),
                currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_MODEL_NOT_FOUND"));
        verify(policyModelRepository, never()).update(eq("inst-1"), eq("model-1"), eq("renamed"),
                eq(SUPPORTED_MODEL), eq(1), eq(false), eq("admin-1"));
        verifyNoInteractions(policyEngine, auditEventPublisher);
    }

    @Test
    void updateRewritesTheModelAndInvalidatesTheEngine() {
        when(policyModelRepository.findById("inst-1", "model-1"))
                .thenReturn(model("model-1", false, SUPPORTED_MODEL));
        when(policyModelRepository.update("inst-1", "model-1", "renamed", SUPPORTED_MODEL, 0,
                false, "admin-1")).thenReturn(true);

        PolicyModelViews.PolicyModelView updated = service.update("model-1",
                new PolicyModelViews.PolicyModelRequest("renamed", SUPPORTED_MODEL, 0, false),
                currentUser);

        assertThat(updated.name()).isEqualTo("renamed");
        assertThat(updated.status()).isZero();
        assertThat(updated.modifiedBy()).isEqualTo("admin-1");
        assertThat(updated.createdBy()).isEqualTo("admin-1");
        verify(policyEngine).invalidate("inst-1");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("POLICY_MODEL_UPDATED"), eq("policy_model"), eq("model-1"),
                anyMap());
    }

    @Test
    void deleteReportsAnUnknownModel() {
        when(policyModelRepository.findById("inst-1", "model-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("model-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_MODEL_NOT_FOUND"));
        verifyNoInteractions(policyEngine, auditEventPublisher);
    }

    @Test
    void deleteRemovesTheModelWithinTheInstitution() {
        when(policyModelRepository.findById("inst-1", "model-1"))
                .thenReturn(model("model-1", false, SUPPORTED_MODEL));
        when(policyModelRepository.delete("inst-1", "model-1")).thenReturn(true);

        service.delete("model-1", currentUser);

        verify(policyModelRepository).delete("inst-1", "model-1");
        verify(policyEngine).invalidate("inst-1");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("POLICY_MODEL_DELETED"), eq("policy_model"), eq("model-1"),
                anyMap());
    }

    @Test
    void validateReportsAStoredTextOutsideTheSubset() {
        when(policyModelRepository.findById("inst-1", "model-1"))
                .thenReturn(model("model-1", false, "not a model"));

        PolicyModelViews.PolicyModelValidationView view = service.validate("model-1", currentUser);

        assertThat(view.valid()).isFalse();
        assertThat(view.detail()).contains("Policy model content must follow a section header");
    }

    @Test
    void validateAcceptsTheStoredSubset() {
        when(policyModelRepository.findById("inst-1", "model-1"))
                .thenReturn(model("model-1", false, SUPPORTED_MODEL));

        PolicyModelViews.PolicyModelValidationView view = service.validate("model-1", currentUser);

        assertThat(view.id()).isEqualTo("model-1");
        assertThat(view.valid()).isTrue();
        assertThat(view.detail()).isNull();
    }

    private static PolicyModel model(String id, boolean isDefault, String modelText) {
        return new PolicyModel(id, "inst-1", id, modelText, 1, isDefault, "admin-1",
                Instant.EPOCH, null, null);
    }
}