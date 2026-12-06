package cn.tolim.brainid.communal.protocol.authorize.access;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class ProtectedAppGuardTest {

    @AfterEach
    void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void recognizesConfiguredProtectedApplications() {
        UserInfo user = new UserInfo();
        user.setProtectedApps("app-1,app-2");

        assertThat(ProtectedAppGuard.isProtected(user, "app-1")).isTrue();
        assertThat(ProtectedAppGuard.isProtected(user, "app-3")).isFalse();
        assertThat(ProtectedAppGuard.isProtected(null, "app-1")).isFalse();
    }

    @Test
    void recordsValidationPerApplicationInSession() {
        bindRequest();
        UserInfo user = new UserInfo();
        user.setProtectedApps("app-1");

        assertThat(ProtectedAppGuard.isValidated("app-1")).isFalse();
        ProtectedAppGuard.markValidated("app-1");
        assertThat(ProtectedAppGuard.isValidated("app-1")).isTrue();
        assertThat(ProtectedAppGuard.isValidated("app-2")).isFalse();
        assertThat(ProtectedAppGuard.isProtected(user, "app-1")).isTrue();
    }

    private static void bindRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));
    }
}