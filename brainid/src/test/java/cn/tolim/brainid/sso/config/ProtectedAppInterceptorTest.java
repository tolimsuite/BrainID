package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProtectedAppInterceptorTest {

    private final AppsService appsService = mock(AppsService.class);
    private final ProtectedAppInterceptor interceptor = new ProtectedAppInterceptor(appsService);

    @Test
    void resolvesTheApplicationSegmentFromAProtocolPath() {
        when(appsService.get("oauth", true)).thenReturn(null);
        when(appsService.get("v20", true)).thenReturn(null);
        when(appsService.get("app-1", true)).thenReturn(app("app-1", "i-1"));

        assertThat(interceptor.resolveProtectedAppId("oauth/v20/app-1/authorize", "i-1"))
                .isEqualTo("app-1");
    }

    @Test
    void ignoresApplicationsFromAnotherInstitution() {
        when(appsService.get("app-2", true)).thenReturn(app("app-2", "i-2"));

        assertThat(interceptor.resolveProtectedAppId("app-2", "i-1")).isNull();
    }

    @Test
    void returnsNullWhenNoPathSegmentIsAnApplication() {
        when(appsService.get("sign", true)).thenReturn(null);

        assertThat(interceptor.resolveProtectedAppId("sign", "i-1")).isNull();
    }

    private static Apps app(String id, String instId) {
        Apps app = new Apps();
        app.setId(id);
        app.setInstId(instId);
        return app;
    }
}