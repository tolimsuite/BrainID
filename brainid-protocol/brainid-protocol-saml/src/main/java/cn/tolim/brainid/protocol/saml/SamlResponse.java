package cn.tolim.brainid.protocol.saml;

public record SamlResponse(String samlResponseBase64, String acsUrl, String relayState) {}
