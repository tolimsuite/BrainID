package cn.tolim.brainid.sso.federation.oidc;

public record FederatedIdentity(
        String username,
        String email,
        String displayName,
        String givenName,
        String familyName) {
}