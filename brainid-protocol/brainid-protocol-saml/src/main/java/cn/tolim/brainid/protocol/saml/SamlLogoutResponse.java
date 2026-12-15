package cn.tolim.brainid.protocol.saml;

public record SamlLogoutResponse(
    String id, String issuer, String relayState, java.time.Instant issueInstant) {}
