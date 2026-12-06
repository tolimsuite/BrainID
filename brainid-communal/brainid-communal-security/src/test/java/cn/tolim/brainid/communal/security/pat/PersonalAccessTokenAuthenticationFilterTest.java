package cn.tolim.brainid.communal.security.pat;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessToken;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenStatus;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PersonalAccessTokenAuthenticationFilterTest {

    private static final String PRESENTED_TOKEN = "pat_prefix0_secret0";

    private static final String USER_PATH = ApiVersion.PREFIX + "/users/fetch";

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
    void readScopeAllowsAReadRequest() throws Exception {
        givenActiveToken("read");
        MockHttpServletRequest request = request("GET", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        assertThat(PersonalAccessTokenAuthenticationFilter.isAuthenticated(passed(chain))).isTrue();
        assertThat(((MockHttpSession) request.getSession(false))
                .getAttribute(WebConstants.AUTHENTICATION)).isNotNull();
    }

    @Test
    void exposesTokenScopesAndUserIdForEndpointPolicies() throws Exception {
        givenActiveToken("read openapi");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("GET", USER_PATH), new MockHttpServletResponse(), chain);

        assertThat(passed(chain).getAttribute(
                PersonalAccessTokenAuthenticationFilter.SCOPES_ATTRIBUTE))
                .isEqualTo(List.of("read", "openapi"));
        assertThat(passed(chain).getAttribute(
                PersonalAccessTokenAuthenticationFilter.USER_ID_ATTRIBUTE))
                .isEqualTo("user-1");
    }

    @Test
    void exposesAnEmptyScopeListForATokenWithoutScopes() throws Exception {
        givenActiveToken(null);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("GET", USER_PATH), new MockHttpServletResponse(), chain);

        assertThat(passed(chain).getAttribute(
                PersonalAccessTokenAuthenticationFilter.SCOPES_ATTRIBUTE))
                .isEqualTo(List.of());
    }

    @Test
    void writeScopeRejectsAReadRequestWithAProblem() throws Exception {
        givenActiveToken("write");
        MockHttpServletRequest request = request("GET", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"FORBIDDEN\"")
                .contains("read")
                .doesNotContain(PRESENTED_TOKEN)
                .doesNotContain("secret0");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void readScopeRejectsAWriteRequestWithAProblem() throws Exception {
        givenActiveToken("read");
        MockHttpServletRequest request = request("POST", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"FORBIDDEN\"")
                .contains("write");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void writeScopeAllowsAWriteRequest() throws Exception {
        givenActiveToken("write");
        MockHttpServletRequest request = request("POST", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void headAndOptionsAreReadRequests() throws Exception {
        givenActiveToken("read");
        assertThat(filteredStatus("HEAD", USER_PATH)).isEqualTo(200);
        assertThat(filteredStatus("OPTIONS", USER_PATH)).isEqualTo(200);
    }

    @Test
    void aTokenWithoutScopesKeepsFullAccess() throws Exception {
        givenActiveToken(null);
        assertThat(filteredStatus("GET", USER_PATH)).isEqualTo(200);
        assertThat(filteredStatus("POST", USER_PATH)).isEqualTo(200);
        assertThat(filteredStatus("DELETE", USER_PATH)).isEqualTo(200);
    }

    @Test
    void anInvalidTokenIsRejectedWithoutABody() throws Exception {
        when(tokenService.verify(PRESENTED_TOKEN)).thenReturn(Optional.empty());
        MockHttpServletRequest request = request("GET", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE))
                .isEqualTo("Bearer error=\"invalid_token\"");
        assertThat(response.getContentAsString()).isEmpty();
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void aLockedUserIsRejected() throws Exception {
        when(tokenService.verify(PRESENTED_TOKEN)).thenReturn(Optional.of(token(null)));
        UserInfo user = activeUser();
        user.setIsLocked(ConstsStatus.LOCK);
        when(userInfoService.findById("user-1")).thenReturn(user);
        MockHttpServletRequest request = request("GET", USER_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void thePersonalTokenIsHiddenFromDownstreamFilters() throws Exception {
        givenActiveToken(null);
        MockHttpServletRequest request = request("GET", USER_PATH);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(passed(chain).getHeader(HttpHeaders.AUTHORIZATION)).isNull();
    }

    @Test
    void pathsOutsideTheApiPrefixAreUntouched() throws Exception {
        MockHttpServletRequest request = request("GET", "/login/get");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(PersonalAccessTokenAuthenticationFilter.isAuthenticated(passed(chain)))
                .isFalse();
    }

    @Test
    void protocolEndpointsNeverInheritAPersonalTokenIdentity() throws Exception {
        MockHttpServletRequest request =
                request("POST", ApiVersion.PREFIX + "/authz/oauth/v20/token");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(PersonalAccessTokenAuthenticationFilter.isAuthenticated(passed(chain)))
                .isFalse();
    }

    private void givenActiveToken(String scopes) {
        when(tokenService.verify(PRESENTED_TOKEN)).thenReturn(Optional.of(token(scopes)));
        when(userInfoService.findById("user-1")).thenReturn(activeUser());
        when(loginService.grantAuthority(any())).thenReturn(Set.<GrantedAuthority>of());
    }

    private int filteredStatus(String method, String path) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request(method, path), response, new MockFilterChain());
        return response.getStatus();
    }

    private static HttpServletRequest passed(MockFilterChain chain) {
        return (HttpServletRequest) chain.getRequest();
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + PRESENTED_TOKEN);
        return request;
    }

    private static PersonalAccessToken token(String scopes) {
        return new PersonalAccessToken("token-1", "inst-1", "user-1", "ci",
                "prefix0", "hash", scopes, Instant.now().plusSeconds(3600), null,
                PersonalAccessTokenStatus.ACTIVE, Instant.now());
    }

    private static UserInfo activeUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }
}