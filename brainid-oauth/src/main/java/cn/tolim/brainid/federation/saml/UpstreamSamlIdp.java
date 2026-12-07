package cn.tolim.brainid.federation.saml;

public record UpstreamSamlIdp(
        String id,
        String instId,
        String name,
        String entityId,
        String oauthUrl,
        String sloUrl,
        String signingCert,
        String nameIdFormat,
        SamlAttributeMapping attributeMapping,
        boolean jitEnabled,
        int status) {

    public static final int ENABLED = 1;
}