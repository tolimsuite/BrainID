package cn.tolim.brainid.communal.web.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfTokenServiceTest {

    private final CsrfProperties properties = new CsrfProperties();

    private final CsrfTokenService service = new CsrfTokenService(properties);

    @Test
    void generatedTokensAreUrlSafeAndDifferPerCall() {
        String first = service.generateToken();
        String second = service.generateToken();

        assertThat(first).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void currentTokenIssuesAReadableCookieAndResponseHeader() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        String token = service.currentToken(new MockHttpServletRequest(), response);

        assertThat(token).hasSize(43);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("XSRF-TOKEN=" + token)
                .contains("Path=/")
                .contains("SameSite=Lax")
                .doesNotContain("HttpOnly");
        assertThat(response.getHeader("X-XSRF-TOKEN")).isEqualTo(token);
    }

    @Test
    void configuredSecureFlagIsAppliedToTheCookie() {
        properties.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.currentToken(new MockHttpServletRequest(), response);

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Secure");
    }

    @Test
    void existingCookieTokenIsReusedWithoutIssuingANewCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("XSRF-TOKEN", "existing-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        String token = service.currentToken(request, response);

        assertThat(token).isEqualTo("existing-token");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(response.getHeader("X-XSRF-TOKEN")).isEqualTo("existing-token");
    }

    @Test
    void matchingTokensCompareEqualAndNullsNeverMatch() {
        assertThat(service.matches("token", "token")).isTrue();
        assertThat(service.matches("token", "other")).isFalse();
        assertThat(service.matches(null, "token")).isFalse();
        assertThat(service.matches("token", null)).isFalse();
    }

    @Test
    void configuredNamesReplaceTheDefaults() {
        properties.setCookieName("CUSTOM-TOKEN");
        properties.setHeaderName("X-CUSTOM-TOKEN");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("CUSTOM-TOKEN", "custom-value"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        String token = service.currentToken(request, response);

        assertThat(token).isEqualTo("custom-value");
        assertThat(service.headerName()).isEqualTo("X-CUSTOM-TOKEN");
        assertThat(response.getHeader("X-CUSTOM-TOKEN")).isEqualTo("custom-value");
    }
}