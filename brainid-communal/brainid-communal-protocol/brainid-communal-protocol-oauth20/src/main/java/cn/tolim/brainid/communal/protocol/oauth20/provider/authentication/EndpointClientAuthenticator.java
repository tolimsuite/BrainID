package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class EndpointClientAuthenticator {

    private static final String BASIC_PREFIX = "Basic ";

    private final AuthenticationManager authenticationManager;

    public EndpointClientAuthenticator(
            @Qualifier("oauth20ClientAuthenticationManager") AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    public String authenticate(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (StringUtils.isNotBlank(authorization)
                && authorization.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
            return authenticate(authorization.substring(BASIC_PREFIX.length()));
        }
        String clientId = request.getParameter("client_id");
        if (StringUtils.isBlank(clientId)) {
            throw new InsufficientAuthenticationException("Client authentication is required.");
        }
        return authenticate(clientId, StringUtils.defaultString(request.getParameter("client_secret")));
    }

    private String authenticate(String encodedCredentials) {
        String credentials;
        try {
            credentials = Base64Utils.decode(encodedCredentials);
        } catch (RuntimeException e) {
            throw new InsufficientAuthenticationException("Invalid client authentication.", e);
        }
        int separator = credentials.indexOf(':');
        if (separator <= 0 || separator == credentials.length() - 1) {
            throw new InsufficientAuthenticationException("Invalid client authentication.");
        }
        return authenticate(credentials.substring(0, separator), credentials.substring(separator + 1));
    }

    private String authenticate(String clientId, String clientSecret) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(clientId, clientSecret));
        if (!authentication.isAuthenticated()) {
            throw new InsufficientAuthenticationException("Client authentication failed.");
        }
        return clientId;
    }
}