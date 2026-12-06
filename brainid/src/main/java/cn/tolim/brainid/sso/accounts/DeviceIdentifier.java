package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.util.Base64;
import java.util.regex.Pattern;

public class DeviceIdentifier {

    public static final String COOKIE_NAME = "BRAINID_DEVICE";
    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{32}");
    private static final int DEVICE_ID_BYTES = 24;
    private static final Duration COOKIE_MAX_AGE = Duration.ofDays(365);

    public String resolve(HttpServletRequest request, HttpServletResponse response) {
        String existing = readExisting(request);
        if (existing != null) {
            return existing;
        }
        String deviceId = newDeviceId();
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, deviceId)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(COOKIE_MAX_AGE)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return deviceId;
    }

    public String readExisting(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName()) && FORMAT.matcher(cookie.getValue()).matches()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String newDeviceId() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(DEVICE_ID_BYTES));
    }
}