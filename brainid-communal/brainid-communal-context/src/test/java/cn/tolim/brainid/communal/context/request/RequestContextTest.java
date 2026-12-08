package cn.tolim.brainid.communal.context.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class RequestContextTest {

    @Test
    void keepsFields() {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "user-1", "tenant-1");

        assertThat(context.traceId()).isEqualTo("trace-1");
        assertThat(context.clientIp()).isEqualTo("203.0.113.7");
        assertThat(context.subjectId()).isEqualTo("user-1");
        assertThat(context.tenantId()).isEqualTo("tenant-1");
    }

    @Test
    void rejectsBlankTraceId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RequestContext(" ", null, null, null))
                .withMessage("traceId must not be blank");
    }

    @Test
    void rejectsBlankOptionalFields() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RequestContext("trace-1", " ", null, null))
                .withMessage("clientIp must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RequestContext("trace-1", null, " ", null))
                .withMessage("subjectId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RequestContext("trace-1", null, null, " "))
                .withMessage("tenantId must not be blank");
    }

    @Test
    void createsUpdatedCopyWithoutChangingOriginal() {
        RequestContext original = new RequestContext("trace-1", "203.0.113.7", null, "tenant-1");

        RequestContext updated = original.withSubjectId("user-1");

        assertThat(updated.subjectId()).isEqualTo("user-1");
        assertThat(updated.traceId()).isEqualTo("trace-1");
        assertThat(updated.clientIp()).isEqualTo("203.0.113.7");
        assertThat(updated.tenantId()).isEqualTo("tenant-1");
        assertThat(original.subjectId()).isNull();
    }

    @Test
    void withMethodsRejectBlankValues() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withClientIp(" "))
                .withMessage("clientIp must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withSubjectId(" "))
                .withMessage("subjectId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withTenantId(" "))
                .withMessage("tenantId must not be blank");
    }

    @Test
    void withMethodsRejectMissingValues() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withClientIp(null))
                .withMessage("clientIp must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withSubjectId(null))
                .withMessage("subjectId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> context.withTenantId(null))
                .withMessage("tenantId must not be blank");
    }
}