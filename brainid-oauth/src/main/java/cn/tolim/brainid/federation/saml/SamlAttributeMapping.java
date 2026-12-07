package cn.tolim.brainid.federation.saml;

public record SamlAttributeMapping(
        String username,
        String email,
        String displayName) {
}