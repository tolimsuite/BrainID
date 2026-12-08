package cn.tolim.brainid.protocol.oauth2.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

public final class SaTokenProtocolTokenExtractor implements ProtocolTokenExtractor {

    private final SaTokenSettings settings;

    public SaTokenProtocolTokenExtractor(SaTokenSettings settings) {
        this.settings = settings;
    }

    @Override
    public String extract(HttpServletRequest request) {
        String tokenValue = null;
        if (this.settings.readBody()) {
            tokenValue = request.getParameter(this.settings.tokenName());
        }
        if (tokenValue == null && this.settings.readHeader()) {
            tokenValue = request.getHeader(this.settings.tokenName());
        }
        if (tokenValue == null && this.settings.readCookie()) {
            tokenValue = cookieValue(request);
        }
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }
        String prefix = this.settings.tokenPrefix();
        if (!prefix.isEmpty()) {
            String marker = prefix + " ";
            if (!tokenValue.startsWith(marker)) {
                return null;
            }
            tokenValue = tokenValue.substring(marker.length());
        }
        return tokenValue.isBlank() ? null : tokenValue;
    }

    private String cookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (this.settings.tokenName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}