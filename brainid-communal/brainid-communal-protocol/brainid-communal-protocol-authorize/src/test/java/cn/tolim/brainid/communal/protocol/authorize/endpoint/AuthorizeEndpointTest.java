package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthorizeEndpointTest {

    @Test
    void returnsRefusedPageWhenApplicationAccessIsDenied() {
        ApplicationAccessGuard guard = mock(ApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        AuthorizeEndpoint endpoint = new AuthorizeEndpoint() {
            @Override
            protected Apps getApp(String id) {
                Apps app = new Apps();
                app.setId(id);
                app.setAppName("OAuth App");
                return app;
            }
        };
        endpoint.setApplicationAccessGuard(guard);

        ModelAndView result = endpoint.authorize(
                new MockHttpServletRequest(), "app-1");

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
    }
}
