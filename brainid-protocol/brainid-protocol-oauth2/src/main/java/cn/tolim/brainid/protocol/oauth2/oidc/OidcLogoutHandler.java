package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

public final class OidcLogoutHandler implements LogoutHandler {

    private final List<OidcLogoutListener> listeners;
    private final SecurityContextLogoutHandler securityContextLogoutHandler = new SecurityContextLogoutHandler();

    public OidcLogoutHandler(List<OidcLogoutListener> listeners) {
        this.listeners = List.copyOf(listeners);
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        if (!(authentication instanceof OidcLogoutAuthenticationToken oidcLogoutAuthentication)) {
            return;
        }
        if (oidcLogoutAuthentication.isPrincipalAuthenticated()) {
            this.securityContextLogoutHandler.logout(
                    request, response, (Authentication) oidcLogoutAuthentication.getPrincipal());
        }
        this.listeners.forEach(listener -> listener.onLogout(request, oidcLogoutAuthentication));
    }
}