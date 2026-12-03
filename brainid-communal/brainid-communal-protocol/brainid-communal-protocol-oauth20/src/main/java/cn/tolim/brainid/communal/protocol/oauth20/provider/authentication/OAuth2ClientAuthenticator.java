package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public final class OAuth2ClientAuthenticator {

    private static final String BASIC_PREFIX = "Basic ";

    private final AuthenticationManager authenticationManager;

    public OAuth2ClientAuthenticator(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    public String authenticate(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (StringUtils.isBlank(authorization)
                || !authorization.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
            throw new InsufficientAuthenticationException("Client authentication required.");
        }

        String credentials;
        try {
            credentials = Base64Utils.decode(authorization.substring(BASIC_PREFIX.length()));
        } catch (RuntimeException e) {
            throw new InsufficientAuthenticationException("Invalid client authentication.", e);
        }

        int separator = credentials.indexOf(':');
        if (separator <= 0 || separator == credentials.length() - 1) {
            throw new InsufficientAuthenticationException("Invalid client authentication.");
        }

        String clientId = credentials.substring(0, separator);
        String clientSecret = credentials.substring(separator + 1);
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(clientId, clientSecret));
            if (!authentication.isAuthenticated()) {
                throw new InsufficientAuthenticationException("Client authentication failed.");
            }
            return authentication.getName();
        } catch (AuthenticationException e) {
            throw new InsufficientAuthenticationException("Client authentication failed.", e);
        }
    }
}
