package cn.tolim.brainid.sso.federation.oidc;

public record FederationOidcIdp(
        String id,
        String instId,
        String issuer,
        String clientId,
        String clientSecret,
        String scopes,
        String authorizationEndpoint,
        String tokenEndpoint,
        String userinfoEndpoint,
        String jwksUri,
        String attributeMapping,
        boolean jitEnabled) {
}