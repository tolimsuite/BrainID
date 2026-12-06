package cn.tolim.brainid.communal.web.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfTokenFilterTest {

    private static final String UC_PROFILE_PATH = ApiVersion.PREFIX + "/uc/profile";

    private final CsrfProperties properties = new CsrfProperties();

    private final CsrfTokenService tokenService = new CsrfTokenService(properties);

    private final CsrfTokenFilter filter = new CsrfTokenFilter(tokenService);

    @Test
    void stateChangingRequestWithoutTokenIsForbidden() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", UC_PROFILE_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"status\":403")
                .contains("\"code\":\"CSRF_TOKEN_INVALID\"");
    }

    @Test
    void mismatchedHeaderTokenIsForbidden() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", UC_PROFILE_PATH);
        request.setCookies(new Cookie("XSRF-TOKEN", "cookie-token"));
        request.addHeader("X-XSRF-TOKEN", "header-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void headerTokenWithoutCookieIsForbidden() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", UC_PROFILE_PATH);
        request.addHeader("X-XSRF-TOKEN", "header-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void matchingCookieAndHeaderAreAllowed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", UC_PROFILE_PATH);
        request.setCookies(new Cookie("XSRF-TOKEN", "shared-token"));
        request.addHeader("X-XSRF-TOKEN", "shared-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void signLoginPostSkipsTokenValidation() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", ApiVersion.PREFIX + "/sign/login/signin");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void exemptPasswordlessFederationDeviceAndWsfedPathsSkipTokenValidation() throws Exception {
        String[] paths = {
                "/sign/passwordless/magic-link/consume",
                "/sign/federation/authorize",
                "/sign/face/verify",
                "/sign/device/approve",
                "/sign/wsfed",
                "/sign/wsfederation"
        };
        for (String path : paths) {
            MockHttpServletRequest request =
                    new MockHttpServletRequest("POST", ApiVersion.PREFIX + path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            AtomicBoolean forwarded = new AtomicBoolean();

            filter.doFilter(request, response, chain(forwarded));

            assertThat(forwarded).as(path).isTrue();
        }
    }

    @Test
    void protectedSignPathStillRequiresTheToken() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", ApiVersion.PREFIX + "/sign/invitations/accept");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void stateChangingRequestOutsideTheProtectedPathsSkipsTokenValidation() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", ApiVersion.PREFIX + "/login/signin");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
    }

    @Test
    void safeApiRequestReceivesADoubleSubmitToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", UC_PROFILE_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("XSRF-TOKEN=")
                .contains("SameSite=Lax");
        assertThat(response.getHeader("X-XSRF-TOKEN")).isNotBlank();
    }

    @Test
    void tokenEndpointIssuesItsOwnTokenWithoutAFilterCookie() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", ApiVersion.PREFIX + "/uc/csrf");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
        assertThat(response.getHeader("X-XSRF-TOKEN")).isNull();
    }

    @Test
    void safeRequestOutsideTheApiPrefixReceivesNoToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/metadata/version");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.doFilter(request, response, chain(forwarded));

        assertThat(forwarded).isTrue();
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(response.getHeader("X-XSRF-TOKEN")).isNull();
    }

    private static FilterChain chain(AtomicBoolean forwarded) {
        return (request, response) -> forwarded.set(true);
    }
}