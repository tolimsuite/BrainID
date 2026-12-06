package cn.tolim.brainid.sso.federation.saml;

public record SamlFederationRequest(
        String requestId,
        String idpId,
        String audience,
        String acsUrl,
        String relayState) {
}