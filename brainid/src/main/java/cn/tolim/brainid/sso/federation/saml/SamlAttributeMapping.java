package cn.tolim.brainid.sso.federation.saml;

public record SamlAttributeMapping(
        String username,
        String email,
        String displayName) {
}