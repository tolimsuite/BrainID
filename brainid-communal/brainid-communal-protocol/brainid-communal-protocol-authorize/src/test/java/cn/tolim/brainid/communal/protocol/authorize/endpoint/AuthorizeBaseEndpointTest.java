package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.query.Condition;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizeBaseEndpointTest {

    @BeforeEach
    void bindRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void rejectsApplicationFromAnotherInstitution() {
        Apps app = app("app-1", "inst-b");
        TestEndpoint endpoint = endpoint();
        when(endpoint.appsService.get("app-1", true)).thenReturn(app);

        assertThatThrownBy(() -> endpoint.app("app-1", user()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void queriesUserDefinedCredentialByApplicationUserAndInstitution() {
        Apps app = app("app-1", "inst-1");
        app.setCredential(Apps.CREDENTIALS.USER_DEFINED);
        TestEndpoint endpoint = endpoint();
        when(endpoint.appsService.get("app-1", true)).thenReturn(app);
        when(endpoint.accountsService.get(any(Query.class))).thenReturn(null);

        endpoint.accounts(app, user());

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(endpoint.accountsService).get(query.capture());
        assertThat(query.getValue().getConditions())
                .extracting(Condition::column)
                .containsExactly("appId", "userid", "instId");
    }

    @Test
    void credentialInitializationRedirectsToFrontendInsteadOfMissingView() {
        TestEndpoint endpoint = endpoint();
        ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getFrontendUri()).thenReturn("https://frontend.example");
        endpoint.applicationConfig = applicationConfig;

        ModelAndView modelAndView = endpoint.initCredentialView("app-1", "/callback");

        assertThat(modelAndView.getViewName()).isEqualTo(
                "redirect:https://frontend.example/#/authz/credential"
                        + "?appId=app-1&redirect_uri=/callback");
    }

    private TestEndpoint endpoint() {
        TestEndpoint endpoint = new TestEndpoint();
        endpoint.appsService = mock(AppsService.class);
        endpoint.accountsService = mock(AccountsService.class);
        return endpoint;
    }

    private Apps app(String id, String instId) {
        Apps app = new Apps();
        app.setId(id);
        app.setAppName("Example");
        app.setInstId(instId);
        return app;
    }

    private UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }

    private static final class TestEndpoint extends AuthorizeBaseEndpoint {

        private Apps app(String id, UserInfo userInfo) {
            return getApp(id, userInfo);
        }

        private Accounts accounts(Apps app, UserInfo userInfo) {
            return getAccounts(app, userInfo);
        }
    }
}
