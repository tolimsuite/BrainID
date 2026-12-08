package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.Map;

import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

public final class OidcTokenCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

    private final OidcClaimsResolver claimsResolver;

    public OidcTokenCustomizer(OidcClaimsResolver claimsResolver) {
        this.claimsResolver = claimsResolver;
    }

    @Override
    public void customize(JwtEncodingContext context) {
        Map<String, Object> claims = this.claimsResolver.resolve(
                context.getPrincipal().getName(), context.getAuthorizedScopes());
        if (!claims.isEmpty()) {
            context.getClaims().claims(existing -> existing.putAll(claims));
        }
    }
}