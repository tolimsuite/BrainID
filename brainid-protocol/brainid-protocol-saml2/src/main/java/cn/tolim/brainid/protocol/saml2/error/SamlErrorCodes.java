package cn.tolim.brainid.protocol.saml2.error;

public final class SamlErrorCodes {

    public static final String REQUEST_INVALID = "SAML_REQUEST_INVALID";
    public static final String REQUEST_EXPIRED = "SAML_REQUEST_EXPIRED";
    public static final String REQUEST_REPLAYED = "SAML_REQUEST_REPLAYED";
    public static final String REQUEST_UNKNOWN = "SAML_REQUEST_UNKNOWN";
    public static final String REQUEST_ACS_MISMATCH = "SAML_REQUEST_ACS_MISMATCH";
    public static final String RELAY_STATE_INVALID = "SAML_RELAY_STATE_INVALID";
    public static final String FLOW_UNSUPPORTED = "SAML_FLOW_UNSUPPORTED";
    public static final String CLIENT_UNKNOWN = "SAML_CLIENT_UNKNOWN";
    public static final String CLIENT_MISCONFIGURED = "SAML_CLIENT_MISCONFIGURED";
    public static final String SIGNATURE_REQUIRED = "SAML_SIGNATURE_REQUIRED";
    public static final String SIGNATURE_UNVERIFIABLE = "SAML_SIGNATURE_UNVERIFIABLE";
    public static final String SIGNATURE_INVALID = "SAML_SIGNATURE_INVALID";
    public static final String RESPONSE_INVALID = "SAML_RESPONSE_INVALID";

    private SamlErrorCodes() {
    }
}