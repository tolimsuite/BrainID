package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcUserInfoAuthenticationContext;

public final class OidcUserInfoMapper implements Function<OidcUserInfoAuthenticationContext, OidcUserInfo> {

    private final OidcClaimsResolver claimsResolver;

    public OidcUserInfoMapper(OidcClaimsResolver claimsResolver) {
        this.claimsResolver = claimsResolver;
    }

    @Override
    public OidcUserInfo apply(OidcUserInfoAuthenticationContext context) {
        OAuth2Authorization authorization = context.getAuthorization();
        OAuth2Authorization.Token<OidcIdToken> authorizedIdToken = authorization.getToken(OidcIdToken.class);
        OidcIdToken idToken = authorizedIdToken.getToken();
        Set<String> scopes = context.getAccessToken().getScopes();

        Map<String, Object> claims = new LinkedHashMap<>(OidcClaimScopes.filter(idToken.getClaims(), scopes));
        claims.putAll(this.claimsResolver.resolve(idToken.getSubject(), scopes));
        claims.put("sub", idToken.getSubject());
        return new OidcUserInfo(claims);
    }
}