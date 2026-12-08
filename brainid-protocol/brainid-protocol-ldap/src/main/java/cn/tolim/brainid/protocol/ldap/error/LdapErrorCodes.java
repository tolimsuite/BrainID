package cn.tolim.brainid.protocol.ldap.error;

public final class LdapErrorCodes {

    public static final String AUTHENTICATION_FAILED = "LDAP_AUTHENTICATION_FAILED";
    public static final String CONNECTION_FAILED = "LDAP_CONNECTION_FAILED";
    public static final String TLS_CONFIGURATION_FAILED = "LDAP_TLS_CONFIGURATION_FAILED";
    public static final String SEARCH_FAILED = "LDAP_SEARCH_FAILED";
    public static final String USER_NOT_UNIQUE = "LDAP_USER_NOT_UNIQUE";
    public static final String ENTRY_INVALID = "LDAP_ENTRY_INVALID";
    public static final String FILTER_INVALID = "LDAP_FILTER_INVALID";
    public static final String PAGE_UNSUPPORTED = "LDAP_PAGE_UNSUPPORTED";
    public static final String PAGE_CURSOR_INVALID = "LDAP_PAGE_CURSOR_INVALID";
    public static final String PAGE_CURSOR_REPEATED = "LDAP_PAGE_CURSOR_REPEATED";

    private LdapErrorCodes() {
    }
}