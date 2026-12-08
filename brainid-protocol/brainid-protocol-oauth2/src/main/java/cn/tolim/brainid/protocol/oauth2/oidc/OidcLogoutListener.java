package cn.tolim.brainid.protocol.oauth2.oidc;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;

public interface OidcLogoutListener {

    void onLogout(HttpServletRequest request, OidcLogoutAuthenticationToken authentication);
}