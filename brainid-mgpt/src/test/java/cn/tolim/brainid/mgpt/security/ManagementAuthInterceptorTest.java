package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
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
                mock(AuthTokenService.class), mock(SessionManager.class), problemWriter);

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
                authTokenService, sessionManager, problemWriter);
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
}
