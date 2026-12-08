package cn.tolim.brainid.communal.data.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.List;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import net.sf.jsqlparser.expression.StringValue;
import org.junit.jupiter.api.Test;

class RequestContextTenantLineHandlerTest {

    private static final String NO_TENANT_MESSAGE =
            "brainid.data.permission tenant tables require a tenant id but the request context has none";
    private static final RequestContext TENANT_CONTEXT =
            new RequestContext("trace-1", null, "subject-1", "tenant-a");

    private final RequestContextTenantLineHandler handler =
            new RequestContextTenantLineHandler(List.of("brainid_accounts", "brainid_clients"));

    @Test
    void resolvesTenantIdFromBoundRequestContext() throws Exception {
        StringValue tenantId = (StringValue) RequestContexts.call(TENANT_CONTEXT, handler::getTenantId);

        assertThat(tenantId.getValue()).isEqualTo("tenant-a");
    }

    @Test
    void failsClosedWhenNoRequestContextIsBound() {
        assertThatIllegalStateException()
                .isThrownBy(handler::getTenantId)
                .withMessage(NO_TENANT_MESSAGE);
    }

    @Test
    void failsClosedWhenContextHasNoTenantId() {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", null, null);

        assertThatIllegalStateException()
                .isThrownBy(() -> RequestContexts.run(context, handler::getTenantId))
                .withMessage(NO_TENANT_MESSAGE);
    }

    @Test
    void appliesToConfiguredTenantTables() {
        assertThat(handler.ignoreTable("brainid_accounts")).isFalse();
        assertThat(handler.ignoreTable("brainid_clients")).isFalse();
    }

    @Test
    void ignoresTablesOutsideTenantTableList() {
        assertThat(handler.ignoreTable("brainid_tenants")).isTrue();
        assertThat(handler.ignoreTable("brainid_audit_events")).isTrue();
    }

    @Test
    void comparesTableNamesIgnoringCase() {
        assertThat(handler.ignoreTable("BRAINID_ACCOUNTS")).isFalse();
    }
}