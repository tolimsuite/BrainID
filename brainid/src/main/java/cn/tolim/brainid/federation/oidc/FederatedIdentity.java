package cn.tolim.brainid.federation.oidc;

public record FederatedIdentity(
        String username,
        String email,
        String displayName,
        String givenName,
        String familyName) {
}