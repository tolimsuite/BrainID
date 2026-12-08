package cn.tolim.brainid.protocol.core.domain;

public enum ProtocolType {

    OAUTH2("oauth2"),
    OIDC("oidc"),
    SAML2("saml2"),
    CAS("cas"),
    SCIM("scim"),
    LDAP("ldap");

    private final String databaseValue;

    ProtocolType(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static ProtocolType fromDatabase(String value) {
        return switch (value) {
            case "oauth2" -> OAUTH2;
            case "oidc" -> OIDC;
            case "saml2" -> SAML2;
            case "cas" -> CAS;
            case "scim" -> SCIM;
            case "ldap" -> LDAP;
            default -> throw new IllegalArgumentException("unknown protocol type: " + value);
        };
    }
}