package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class OidcClaimsResolver {

    private final List<OidcClaimsProvider> providers;

    public OidcClaimsResolver(List<OidcClaimsProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    public Map<String, Object> resolve(String subjectId, Set<String> scopes) {
        Map<String, Object> claims = new LinkedHashMap<>();
        for (OidcClaimsProvider provider : this.providers) {
            claims.putAll(provider.claims(subjectId));
        }
        return OidcClaimScopes.filter(claims, scopes);
    }
}