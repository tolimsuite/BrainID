package cn.tolim.brainid.communal.web.security;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.util.Base64;

public class CsrfTokenService {

    static final int TOKEN_BYTES = 32;

    private static final String SAME_SITE_LAX = "Lax";

    private final CsrfProperties properties;

    public CsrfTokenService(CsrfProperties properties) {
        this.properties = properties;
    }

    public String headerName() {
        return properties.getHeaderName();
    }

    public String currentToken(HttpServletRequest request, HttpServletResponse response) {
        String token = cookieValue(request);
        if (token == null) {
            token = generateToken();
            writeCookie(response, token);
        }
        // The response header lets a script read the token without parsing the cookie jar.
        response.setHeader(properties.getHeaderName(), token);
        return token;
    }

    public String generateToken() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    public String cookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.getCookieName().equals(cookie.getName())) {
                String value = cookie.getValue();
                return value == null || value.isBlank() ? null : value;
            }
        }
        return null;
    }

    public boolean matches(String cookieToken, String headerToken) {
        return cookieToken != null && headerToken != null
                && CryptoFacade.constantTimeEquals(cookieToken, headerToken);
    }

    private void writeCookie(HttpServletResponse response, String token) {
        // The double-submit pattern requires scripts to echo the cookie value, so it cannot be HttpOnly.
        ResponseCookie cookie = ResponseCookie.from(properties.getCookieName(), token)
                .path("/")
                .httpOnly(false)
                .secure(properties.isSecure())
                .sameSite(SAME_SITE_LAX)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}