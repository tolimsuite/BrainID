package cn.tolim.brainid.core.tenant.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.error.TenantRequiredException;
import org.junit.jupiter.api.Test;

class CurrentTenantTest {

    @Test
    void readsTenantCodeFromRequestContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");

        TenantCode code = RequestContexts.call(context, CurrentTenant::code).orElseThrow();

        assertThat(code).isEqualTo(new TenantCode("acme"));
    }

    @Test
    void normalizesTenantCodeFromRequestContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", " Acme ");

        assertThat(RequestContexts.call(context, CurrentTenant::code)).contains(new TenantCode("acme"));
    }

    @Test
    void returnsEmptyWithoutRequestContext() {
        assertThat(CurrentTenant.code()).isEmpty();
    }

    @Test
    void returnsEmptyWhenContextHasNoTenant() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", null);

        assertThat(RequestContexts.call(context, CurrentTenant::code)).isEmpty();
    }

    @Test
    void rejectsContextTenantThatIsNotAValidTenantCode() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme corp");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> RequestContexts.call(context, CurrentTenant::code))
                .withMessage("tenant code must match [a-z][a-z0-9_-]{1,63} but was acme corp");
    }

    @Test
    void requireReturnsTenantCodeWithinContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");

        assertThat(RequestContexts.call(context, CurrentTenant::require)).isEqualTo(new TenantCode("acme"));
    }

    @Test
    void requireFailsWithoutTenant() {
        assertThatExceptionOfType(TenantRequiredException.class)
                .isThrownBy(CurrentTenant::require)
                .withMessage("tenant is required")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_REQUIRED));
    }
}