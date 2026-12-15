package cn.tolim.brainid.protocol.saml;

public record SamlLogoutRequest(
    String id, String issuer, String nameId, String relayState, java.time.Instant issueInstant) {}
