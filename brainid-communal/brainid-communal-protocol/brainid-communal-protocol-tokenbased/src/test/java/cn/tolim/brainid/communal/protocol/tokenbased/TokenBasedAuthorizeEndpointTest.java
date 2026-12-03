package cn.tolim.brainid.communal.protocol.tokenbased;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsTokenBasedDetailsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class TokenBasedAuthorizeEndpointTest {

    @Test
    void returnsRefusedPageWithoutWritingCookieWhenApplicationAccessIsDenied() {
        AppsTokenBasedDetails details = new AppsTokenBasedDetails();
        details.setId("app-1");
        details.setAppName("Token App");
        AtomicInteger cookies = new AtomicInteger();
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("addCookie")) {
                        cookies.incrementAndGet();
                    }
                    return defaultValue(method.getReturnType());
                });
        TestEndpoint endpoint = new TestEndpoint();
        endpoint.tokenBasedDetailsService = detailsService(details);
        endpoint.useGuard(denyingGuard());

        ModelAndView result = endpoint.authorize(
                null, response, "app-1", user());

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
        assertThat(cookies).hasValue(0);
    }

    private AppsTokenBasedDetailsService detailsService(AppsTokenBasedDetails details) {
        return (AppsTokenBasedDetailsService) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{AppsTokenBasedDetailsService.class},
                (proxy, method, args) -> method.getName().equals("get")
                        ? details : defaultValue(method.getReturnType()));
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

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0F;
        }
        if (type == double.class) {
            return 0D;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    private static final class TestEndpoint extends TokenBasedAuthorizeEndpoint {
        private void useGuard(ApplicationAccessGuard guard) {
            this.applicationAccessGuard = guard;
        }

        @Override
        protected Apps getApp(String id) {
            Apps app = new Apps();
            app.setId(id);
            app.setAppName("Token App");
            return app;
        }
    }
}
