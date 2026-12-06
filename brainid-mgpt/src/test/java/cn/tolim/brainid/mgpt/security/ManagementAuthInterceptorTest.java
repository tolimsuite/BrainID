package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ManagementAuthInterceptorTest {

    @AfterEach
    void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void sessionAuthenticationWithoutBearerIsRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/apis/brainid.tolim.cn/v1alpha1/apps/get/app-1");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION, mock(Authentication.class));
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ManagementProblemWriter problemWriter = new ManagementProblemWriter(
                JsonMapper.builder().build(), "/problems");
        ManagementAuthInterceptor interceptor = new ManagementAuthInterceptor(
                mock(AuthTokenService.class), mock(SessionManager.class), problemWriter,
                mock(ConsoleScopeGuard.class));

        interceptor.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(chain.getRequest()).isNull();
        assertThat(session.getAttribute(WebConstants.AUTHENTICATION)).isNull();
        assertThat(response.getContentAsString()).contains("\"code\":\"UNAUTHORIZED\"");
    }

    @Test
    void nonAdministratorBearerIsForbidden() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/apis/brainid.tolim.cn/v1alpha1/apps/get/app-1");
        request.addHeader("Authorization", "Bearer non-admin-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ManagementProblemWriter problemWriter = new ManagementProblemWriter(
                JsonMapper.builder().build(), "/problems");
        AuthTokenService authTokenService = mock(AuthTokenService.class);
        SessionManager sessionManager = mock(SessionManager.class);
        UserInfo user = new UserInfo();
        user.setId("user-2");
        user.setInstId("inst-2");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(false);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        Session session = new Session("session-2", authentication);
        when(authTokenService.validateJwtToken("non-admin-token")).thenReturn(true);
        when(authTokenService.resolveJWTID("non-admin-token")).thenReturn("session-2");
        when(sessionManager.get("session-2")).thenReturn(session);
        ManagementAuthInterceptor interceptor = new ManagementAuthInterceptor(
                authTokenService, sessionManager, problemWriter,
                mock(ConsoleScopeGuard.class));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request));

        try {
            interceptor.doFilter(request, response, chain);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(chain.getRequest()).isNull();
        assertThat(response.getContentAsString())
                .contains("\"code\":\"FORBIDDEN\"")
                .contains("/problems/access_denied");
    }

    @Test
    void projectAdminIsAllowedOnApplicationPaths() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasProjectScope("inst-1", "user-1")).thenReturn(true);

        interceptor(scopeGuard).doFilter(
                authenticatedRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/apps/fetch"),
                response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void projectAdminIsForbiddenOnOrganizationPaths() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasProjectScope("inst-1", "user-1")).thenReturn(true);

        interceptor(scopeGuard).doFilter(
                authenticatedRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/users/fetch"),
                response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void orgAdminIsAllowedOnUserPaths() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasOrgScope("inst-1", "user-1")).thenReturn(true);

        interceptor(scopeGuard).doFilter(
                authenticatedRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/users/fetch"),
                response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void orgAdminIsAllowedOnApplicationPaths() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasOrgScope("inst-1", "user-1")).thenReturn(true);

        interceptor(scopeGuard).doFilter(
                authenticatedRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/apps/fetch"),
                response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void projectAdminIsForbiddenOnConfigurationAndPolicyPaths() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasProjectScope("inst-1", "user-1")).thenReturn(true);

        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/config/institutions/get");
        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/policies/fetch");
    }

    @Test
    void orgAdminIsForbiddenOnConfigurationAndPolicyPaths() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasOrgScope("inst-1", "user-1")).thenReturn(true);

        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/config/institutions/get");
        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/policies/fetch");
    }

    @Test
    void instanceAdminIsAllowedOnEveryManagementPath() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.isInstanceAdmin("inst-1", "user-1")).thenReturn(true);

        assertAllowed(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/config/institutions/get");
        assertAllowed(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/policies/fetch");
        assertAllowed(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/orgs/fetch");
        assertAllowed(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/users/fetch");
        assertAllowed(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/apps/fetch");
    }

    @Test
    void administratorsWithoutAnyConsoleScopeAreForbidden() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);

        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/apps/fetch");
        assertForbidden(scopeGuard, "/apis/brainid.tolim.cn/v1alpha1/users/fetch");
    }

    @Test
    void personalAccessTokenSkipsTheBearerCheckAndKeepsItsPrincipal() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasProjectScope("inst-1", "user-1")).thenReturn(true);
        MockHttpServletRequest request = personalAccessTokenRequest(
                "GET", "/apis/brainid.tolim.cn/v1alpha1/apps/fetch");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        try {
            interceptor(scopeGuard).doFilter(request, response, chain);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(chain.getRequest()).isNotNull();
        assertThat(request.getSession(false).getAttribute(WebConstants.AUTHENTICATION)).isNotNull();
    }

    @Test
    void personalAccessTokenWithoutConsoleScopeIsForbidden() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        MockHttpServletRequest request = personalAccessTokenRequest(
                "GET", "/apis/brainid.tolim.cn/v1alpha1/apps/fetch");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        try {
            interceptor(scopeGuard).doFilter(request, response, chain);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(chain.getRequest()).isNull();
        assertThat(response.getContentAsString()).contains("\"code\":\"FORBIDDEN\"");
    }

    @Test
    void personalAccessTokenIsForbiddenOnInstanceOnlyPaths() throws Exception {
        ConsoleScopeGuard scopeGuard = mock(ConsoleScopeGuard.class);
        when(scopeGuard.hasProjectScope("inst-1", "user-1")).thenReturn(true);
        MockHttpServletRequest request = personalAccessTokenRequest(
                "GET", "/apis/brainid.tolim.cn/v1alpha1/policies/fetch");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        try {
            interceptor(scopeGuard).doFilter(request, response, chain);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(chain.getRequest()).isNull();
    }

    private void assertAllowed(ConsoleScopeGuard scopeGuard, String path) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        interceptor(scopeGuard).doFilter(authenticatedRequest("GET", path), response, chain);

        assertThat(response.getStatus()).as(path).isEqualTo(HttpStatus.OK.value());
        assertThat(chain.getRequest()).as(path).isNotNull();
    }

    private void assertForbidden(ConsoleScopeGuard scopeGuard, String path) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        interceptor(scopeGuard).doFilter(authenticatedRequest("GET", path), response, chain);

        assertThat(response.getStatus()).as(path).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(chain.getRequest()).as(path).isNull();
    }

    private ManagementAuthInterceptor interceptor(ConsoleScopeGuard scopeGuard)
            throws java.text.ParseException {
        ManagementProblemWriter problemWriter = new ManagementProblemWriter(
                JsonMapper.builder().build(), "/problems");
        AuthTokenService authTokenService = mock(AuthTokenService.class);
        SessionManager sessionManager = mock(SessionManager.class);
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(false);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authTokenService.validateJwtToken("token-1")).thenReturn(true);
        when(authTokenService.resolveJWTID("token-1")).thenReturn("session-1");
        when(sessionManager.get("session-1")).thenReturn(new Session("session-1", authentication));
        return new ManagementAuthInterceptor(authTokenService, sessionManager,
                problemWriter, scopeGuard);
    }

    private MockHttpServletRequest authenticatedRequest(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.addHeader("Authorization", "Bearer token-1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    private MockHttpServletRequest personalAccessTokenRequest(String method, String path) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(false);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION, authentication);
        request.setSession(session);
        request.setAttribute(
                PersonalAccessTokenAuthenticationFilter.AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }
}
