package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessToken;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenStatus;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PersonalAccessTokenScopeEnforcementTest {

    private static final String PRESENTED_TOKEN = "pat_prefix1_secret1";

    private static final String READ_PATH = ApiVersion.PREFIX + "/uc/profile";

    private static final String WRITE_PATH = ApiVersion.PREFIX + "/uc/password";

    private final PersonalAccessTokenService tokenService = mock(PersonalAccessTokenService.class);

    private final UserInfoService userInfoService = mock(UserInfoService.class);

    private final LoginService loginService = mock(LoginService.class);

    private final PersonalAccessTokenAuthenticationFilter filter =
            new PersonalAccessTokenAuthenticationFilter(tokenService, userInfoService, loginService);

    @AfterEach
    void resetSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aReadScopeTokenCallsOAuthReadEndpoints() throws Exception {
        givenToken("read");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("GET", READ_PATH), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(PersonalAccessTokenAuthenticationFilter.isAuthenticated(
                (jakarta.servlet.http.HttpServletRequest) chain.getRequest())).isTrue();
    }

    @Test
    void aReadScopeTokenCannotCallOAuthWriteEndpoints() throws Exception {
        givenToken("read");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("POST", WRITE_PATH), response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"FORBIDDEN\"")
                .doesNotContain(PRESENTED_TOKEN);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void aTokenWithoutScopesKeepsFullAccessOnOAuthPaths() throws Exception {
        givenToken(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("POST", WRITE_PATH), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    private void givenToken(String scopes) {
        PersonalAccessToken token = new PersonalAccessToken("token-1", "inst-1", "user-1", "cli",
                "prefix1", "hash", scopes, Instant.now().plusSeconds(3600), null,
                PersonalAccessTokenStatus.ACTIVE, Instant.now());
        when(tokenService.verify(PRESENTED_TOKEN)).thenReturn(Optional.of(token));
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        when(userInfoService.findById("user-1")).thenReturn(user);
        when(loginService.grantAuthority(any())).thenReturn(Set.<GrantedAuthority>of());
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + PRESENTED_TOKEN);
        return request;
    }
}