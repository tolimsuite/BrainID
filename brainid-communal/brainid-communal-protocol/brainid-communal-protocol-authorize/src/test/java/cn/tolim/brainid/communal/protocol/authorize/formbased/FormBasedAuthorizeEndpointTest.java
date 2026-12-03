package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FormBasedAuthorizeEndpointTest {

    @Test
    void returnsRefusedPageWhenApplicationAccessIsDenied() {
        AppsFormBasedDetails details = details();
        Apps app = app();
        AppsFormBasedDetailsService detailsService = mock(AppsFormBasedDetailsService.class);
        when(detailsService.get("app-1", true)).thenReturn(details);
        ApplicationAccessGuard guard = mock(ApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        FormBasedAuthorizeEndpoint endpoint = new FormBasedAuthorizeEndpoint() {
            @Override
            protected Apps getApp(String id) {
                return app;
            }

            @Override
            protected Accounts getAccounts(Apps app, UserInfo userInfo) {
                throw new AssertionError("Account must not be resolved after access denial.");
            }
        };
        endpoint.formBasedDetailsService = detailsService;
        ReflectionTestUtils.setField(endpoint, "applicationAccessGuard", guard);

        ModelAndView result = endpoint.authorize(
                new MockHttpServletRequest(), "app-1", user());

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
        assertThat(result.getModel()).containsEntry("model", app);
    }

    @Test
    void disabledEnforcementContinuesToCredentialInitialization() {
        AppsFormBasedDetails details = details();
        Apps app = app();
        AppsFormBasedDetailsService detailsService = mock(AppsFormBasedDetailsService.class);
        when(detailsService.get("app-1", true)).thenReturn(details);
        ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getFrontendUri()).thenReturn("https://frontend.example");
        FormBasedAuthorizeEndpoint endpoint = new FormBasedAuthorizeEndpoint() {
            @Override
            protected Apps getApp(String id) {
                return app;
            }

            @Override
            protected Accounts getAccounts(Apps app, UserInfo userInfo) {
                return null;
            }
        };
        endpoint.formBasedDetailsService = detailsService;
        ReflectionTestUtils.setField(endpoint, "applicationConfig", applicationConfig);
        ReflectionTestUtils.setField(
                endpoint, "applicationAccessGuard", ApplicationAccessGuard.disabled());

        ModelAndView result = endpoint.authorize(
                new MockHttpServletRequest(), "app-1", user());

        assertThat(result.getViewName()).isEqualTo(
                "redirect:https://frontend.example/#/authz/credential"
                        + "?appId=app-1&redirect_uri=/apis/brainid.tolim.cn/v1alpha1/authz/formbased/app-1");
    }

    private Apps app() {
        Apps app = new Apps();
        app.setId("app-1");
        app.setAppName("Form App");
        return app;
    }

    private AppsFormBasedDetails details() {
        AppsFormBasedDetails details = new AppsFormBasedDetails();
        details.setId("app-1");
        return details;
    }

    private UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }
}
