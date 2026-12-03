package cn.tolim.brainid.communal.protocol.extend.endpoint;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;

class ExtendedApiAuthorizeEndpointTest {

    @Test
    void returnsRefusedPageWithoutResolvingCredentialWhenApplicationAccessIsDenied() {
        TestEndpoint endpoint = new TestEndpoint();
        endpoint.useGuard(denyingGuard());

        ModelAndView result = endpoint.authorize(null, "app-1", user());

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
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

    private static final class TestEndpoint extends ExtendedApiAuthorizeEndpoint {
        private void useGuard(ApplicationAccessGuard guard) {
            this.applicationAccessGuard = guard;
        }

        @Override
        protected Apps getApp(String id) {
            Apps app = new Apps();
            app.setId(id);
            app.setAppName("Extended App");
            return app;
        }

        @Override
        protected Accounts getAccounts(Apps app, UserInfo userInfo) {
            throw new AssertionError("Credential must not be resolved after access denial.");
        }
    }
}
