package cn.tolim.brainid.sso.federation.saml;

public record UpstreamSamlIdp(
        String id,
        String instId,
        String name,
        String entityId,
        String ssoUrl,
        String sloUrl,
        String signingCert,
        String nameIdFormat,
        SamlAttributeMapping attributeMapping,
        boolean jitEnabled,
        int status) {

    public static final int ENABLED = 1;
}