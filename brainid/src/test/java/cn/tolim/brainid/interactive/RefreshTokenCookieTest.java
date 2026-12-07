package cn.tolim.brainid.interactive;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RefreshTokenCookieTest {

    @Test
    void issuesAnHttpOnlyLaxCookieScopedToTheRefreshTokenExpiry() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookie.issue(response, "refresh-token");

        assertThat(response.getHeader("Set-Cookie"))
                .startsWith("BRAINID_REFRESH_TOKEN=refresh-token;")
                .contains("Path=/")
                .contains("Max-Age=86400")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .doesNotContain("Secure");
    }

    @Test
    void marksTheCookieSecureWhenConfigured() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookie.issue(response, "refresh-token");

        assertThat(response.getHeader("Set-Cookie")).contains("Secure");
    }

    @Test
    void clearsTheCookieWithAnEmptyValueAndZeroMaxAge() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        cookie.clear(response);

        assertThat(response.getHeader("Set-Cookie"))
                .startsWith("BRAINID_REFRESH_TOKEN=;")
                .contains("Max-Age=0")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/");
    }

    @Test
    void resolvesTheBodyTokenBeforeTheCookie() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), false);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(RefreshTokenCookie.NAME, "cookie-token"));

        assertThat(cookie.resolve(request, "body-token")).isEqualTo("body-token");
    }

    @Test
    void resumesFromTheCookieWhenTheBodyTokenIsBlank() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), false);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(RefreshTokenCookie.NAME, "cookie-token"));

        assertThat(cookie.resolve(request, " ")).isEqualTo("cookie-token");
    }

    @Test
    void rejectsTheRequestWhenNeitherSourceCarriesAToken() {
        RefreshTokenCookie cookie = new RefreshTokenCookie(authJwkConfig(), false);
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatThrownBy(() -> cookie.resolve(request, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("refresh token is required");
    }

    private static AuthJwkConfig authJwkConfig() {
        AuthJwkConfig config = mock(AuthJwkConfig.class);
        when(config.getRefreshExpires()).thenReturn(86400);
        return config;
    }
}