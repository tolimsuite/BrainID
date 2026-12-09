package cn.tolim.brainid.audit.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.audit.annotation.AuditLog;
import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;
import cn.tolim.brainid.audit.service.AuditRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class AuditLogAspectTest {

    private final List<AuditEventDraft> recorded = new ArrayList<>();

    private SampleService target;
    private SampleService service;

    @BeforeEach
    void setUp() {
        target = new SampleService();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new AuditLogAspect(new AuditRecorder(new RecordingRepository(recorded))));
        service = factory.getProxy();
    }

    @Test
    void recordsSuccessWhenTheMethodReturns() {
        String result = service.grantPermission();

        assertThat(result).isEqualTo("granted");
        assertThat(recorded).hasSize(1);
        AuditEventDraft draft = recorded.getFirst();
        assertThat(draft.eventCode()).isEqualTo(AuditEventCodes.PERMISSION_CHANGED);
        assertThat(draft.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(draft.targetType()).isEqualTo("account");
        assertThat(draft.targetId()).isNull();
        assertThat(draft.details()).isEmpty();
    }

    @Test
    void recordsFailureAndRethrowsWhenTheMethodThrows() {
        assertThatThrownBy(service::revokePermission)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("permission storage unavailable");

        assertThat(recorded).hasSize(1);
        AuditEventDraft draft = recorded.getFirst();
        assertThat(draft.eventCode()).isEqualTo(AuditEventCodes.PERMISSION_CHANGED);
        assertThat(draft.outcome()).isEqualTo(AuditOutcome.FAILURE);
        assertThat(draft.targetType()).isEqualTo("account");
        assertThat(draft.details()).isEmpty();
    }

    @Test
    void rejectsBlankCodeWithoutInvokingTheMethod() {
        assertThatIllegalArgumentException()
                .isThrownBy(service::blankCode)
                .withMessageContaining("audit code must not be blank");

        assertThat(target.blankCodeInvocations).isZero();
        assertThat(recorded).isEmpty();
    }

    @Test
    void recordsAbsentTargetTypeAsNull() {
        service.customEvent();

        assertThat(recorded).hasSize(1);
        assertThat(recorded.getFirst().targetType()).isNull();
    }

    @Test
    void annotationIsVisibleAtRuntimeOnMethods() throws Exception {
        AuditLog annotation = SampleService.class.getMethod("grantPermission").getAnnotation(AuditLog.class);

        assertThat(annotation).isNotNull();
        assertThat(annotation.code()).isEqualTo(AuditEventCodes.PERMISSION_CHANGED);
        assertThat(annotation.targetType()).isEqualTo("account");
    }

    public static class SampleService {

        int blankCodeInvocations;

        @AuditLog(code = AuditEventCodes.PERMISSION_CHANGED, targetType = "account")
        public String grantPermission() {
            return "granted";
        }

        @AuditLog(code = AuditEventCodes.PERMISSION_CHANGED, targetType = "account")
        public void revokePermission() {
            throw new IllegalStateException("permission storage unavailable");
        }

        @AuditLog(code = " ")
        public void blankCode() {
            blankCodeInvocations++;
        }

        @AuditLog(code = "CUSTOM_EVENT")
        public void customEvent() {
        }
    }

    private static final class RecordingRepository implements AuditEventRepository {

        private final List<AuditEventDraft> drafts;

        private RecordingRepository(List<AuditEventDraft> drafts) {
            this.drafts = drafts;
        }

        @Override
        public AuditEvent append(AuditEventDraft draft) {
            drafts.add(draft);
            return new AuditEvent(
                    1L,
                    draft.occurredAt(),
                    draft.traceId(),
                    draft.actorId(),
                    draft.eventCode(),
                    draft.targetType(),
                    draft.targetId(),
                    draft.outcome(),
                    draft.details());
        }

        @Override
        public Optional<AuditEvent> find(long id) {
            throw new UnsupportedOperationException("find");
        }

        @Override
        public List<AuditEvent> search(AuditQuery query) {
            throw new UnsupportedOperationException("search");
        }

        @Override
        public long count(AuditQuery query) {
            throw new UnsupportedOperationException("count");
        }

        @Override
        public int purgeBefore(Instant cutoff) {
            throw new UnsupportedOperationException("purgeBefore");
        }
    }
}