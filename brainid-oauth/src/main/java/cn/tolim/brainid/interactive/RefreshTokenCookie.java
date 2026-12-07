package cn.tolim.brainid.interactive;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;

@Component
public class RefreshTokenCookie {

    public static final String NAME = "BRAINID_REFRESH_TOKEN";

    private final AuthJwkConfig authJwkConfig;
    private final boolean secure;

    public RefreshTokenCookie(AuthJwkConfig authJwkConfig,
                              @Value("${brainid.auth.refresh-token.cookie.secure:false}")
                              boolean secure) {
        this.authJwkConfig = authJwkConfig;
        this.secure = secure;
    }

    public void issue(HttpServletResponse response, String refreshToken) {
        write(response, refreshToken, Duration.ofSeconds(authJwkConfig.getRefreshExpires()));
    }

    public void clear(HttpServletResponse response) {
        write(response, "", Duration.ZERO);
    }

    public String resolve(HttpServletRequest request, String bodyToken) {
        if (StringUtils.hasText(bodyToken)) {
            return bodyToken;
        }
        String cookieToken = read(request);
        if (!StringUtils.hasText(cookieToken)) {
            throw new ValidationException("REFRESH_TOKEN_REQUIRED",
                    "A refresh token is required in the request body or the session cookie");
        }
        return cookieToken;
    }

    private String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void write(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}