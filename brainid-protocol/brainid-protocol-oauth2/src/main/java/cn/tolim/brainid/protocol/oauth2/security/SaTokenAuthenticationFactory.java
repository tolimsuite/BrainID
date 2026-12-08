package cn.tolim.brainid.protocol.oauth2.security;

import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;

public final class SaTokenAuthenticationFactory {

    private static final String LOGIN_FACTOR = "sso";

    public Authentication authenticate(LoginSession session) {
        // the host login factor is not visible to the bridge; the authority carries the login time for OIDC auth_time
        List<GrantedAuthority> authorities = List.of(FactorGrantedAuthority.withFactor(LOGIN_FACTOR)
                .issuedAt(session.authenticatedAt())
                .build());
        return UsernamePasswordAuthenticationToken.authenticated(session.loginId(), null, authorities);
    }
}