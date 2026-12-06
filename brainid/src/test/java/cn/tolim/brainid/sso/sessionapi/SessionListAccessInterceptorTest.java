package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class SessionListAccessInterceptorTest {

    private final SessionListAccessInterceptor interceptor = new SessionListAccessInterceptor(
            mock(AuthTokenService.class), mock(SessionManager.class));

    @Test
    void rejectsAnonymousListRequests() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean handled = interceptor.preHandle(request("GET", ApiVersion.PREFIX + "/session"),
                response, new Object());

        assertThat(handled).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void rejectsAnonymousHeadRequestsForTheCollection() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean handled = interceptor.preHandle(request("HEAD", ApiVersion.PREFIX + "/session"),
                response, new Object());

        assertThat(handled).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void rejectsAuthenticatedUsersWithoutTheAdministratorRole() {
        MockHttpServletRequest request = request("GET", ApiVersion.PREFIX + "/session");
        request.getSession().setAttribute(WebConstants.AUTHENTICATION, authentication(false));

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(),
                new Object()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrator");
    }

    @Test
    void allowsAdministrators() throws Exception {
        MockHttpServletRequest request = request("GET", ApiVersion.PREFIX + "/session");
        request.getSession().setAttribute(WebConstants.AUTHENTICATION, authentication(true));

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isTrue();
    }

    @Test
    void doesNotGuardTheCreationOrTheItemEndpoints() throws Exception {
        assertThat(interceptor.preHandle(request("POST", ApiVersion.PREFIX + "/session"),
                new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(interceptor.preHandle(request("GET", ApiVersion.PREFIX + "/session/id-1"),
                new MockHttpServletResponse(), new Object())).isTrue();
    }

    private static MockHttpServletRequest request(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    private static Authentication authentication(boolean administrator) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(administrator);
        return new UsernamePasswordAuthenticationToken(principal, "PASSWORD", List.of());
    }
}