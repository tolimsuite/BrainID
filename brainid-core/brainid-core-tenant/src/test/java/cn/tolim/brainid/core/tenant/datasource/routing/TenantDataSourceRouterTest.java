package cn.tolim.brainid.core.tenant.datasource.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Optional;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import org.junit.jupiter.api.Test;

class TenantDataSourceRouterTest {

    private final TenantDataSourceRouter router = new TenantDataSourceRouter();

    @Test
    void returnsTenantCodeFromRequestContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");

        Optional<String> route = RequestContexts.call(context, router::currentRoute);

        assertThat(route).contains("acme");
    }

    @Test
    void normalizesTenantCodeFromRequestContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", " Acme ");

        assertThat(RequestContexts.call(context, router::currentRoute)).contains("acme");
    }

    @Test
    void returnsEmptyRouteWithoutRequestContext() {
        assertThat(router.currentRoute()).isEmpty();
    }

    @Test
    void returnsEmptyRouteWhenContextHasNoTenant() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", null);

        assertThat(RequestContexts.call(context, router::currentRoute)).isEmpty();
    }

    @Test
    void rejectsContextTenantThatIsNotAValidTenantCode() throws Exception {
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme corp");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> RequestContexts.call(context, router::currentRoute))
                .withMessage("tenant code must match [a-z][a-z0-9_-]{1,63} but was acme corp");
    }
}