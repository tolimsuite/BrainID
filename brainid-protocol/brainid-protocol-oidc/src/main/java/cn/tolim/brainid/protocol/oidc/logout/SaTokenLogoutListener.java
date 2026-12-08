package cn.tolim.brainid.protocol.oidc.logout;

import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutListener;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;
import cn.tolim.brainid.protocol.oauth2.security.ProtocolTokenExtractor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;

public final class SaTokenLogoutListener implements OidcLogoutListener {

    private final ProtocolTokenExtractor tokenExtractor;
    private final LoginSessionResolver sessionResolver;

    public SaTokenLogoutListener(ProtocolTokenExtractor tokenExtractor, LoginSessionResolver sessionResolver) {
        this.tokenExtractor = tokenExtractor;
        this.sessionResolver = sessionResolver;
    }

    @Override
    public void onLogout(HttpServletRequest request, OidcLogoutAuthenticationToken authentication) {
        String tokenValue = this.tokenExtractor.extract(request);
        if (tokenValue != null) {
            this.sessionResolver.logout(tokenValue);
        }
    }
}