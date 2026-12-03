package cn.tolim.brainid.communal.protocol.jwt;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsJwtDetailsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthorizeEndpointTest {

    @Test
    void returnsRefusedPageWithoutLoadingJwtDetailsWhenApplicationAccessIsDenied() {
        AtomicInteger detailLoads = new AtomicInteger();
        AppsJwtDetailsService detailsService = (AppsJwtDetailsService) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{AppsJwtDetailsService.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("get")) {
                        detailLoads.incrementAndGet();
                    }
                    throw new AssertionError("JWT details must not be loaded after access denial.");
                });
        TestEndpoint endpoint = new TestEndpoint();
        endpoint.jwtDetailsService = detailsService;
        endpoint.useGuard(denyingGuard());

        ModelAndView result = endpoint.authorize(
                null, null, "app-1", user());

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
        assertThat(detailLoads).hasValue(0);
    }

    private ApplicationAccessGuard denyingGuard() {
        return new ApplicationAccessGuard(
                (instId, appId, userId, administrator) -> {
                    throw new AssertionError("Denied guard must not call the service.");
                }, true) {
            @Override
            public boolean isAllowed(String appId) {
                return false;
            }
        };
    }

    private UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }

    private static final class TestEndpoint extends JwtAuthorizeEndpoint {
        private void useGuard(ApplicationAccessGuard guard) {
            this.applicationAccessGuard = guard;
        }

        @Override
        protected Apps getApp(String id) {
            Apps app = new Apps();
            app.setId(id);
            app.setAppName("JWT App");
            return app;
        }
    }
}
