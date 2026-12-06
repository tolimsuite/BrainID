package cn.tolim.brainid.sso.radius;

public final class RadiusProtocol {

    public static final int ACCESS_REQUEST = 1;
    public static final int ACCESS_ACCEPT = 2;
    public static final int ACCESS_REJECT = 3;
    public static final int ACCOUNTING_REQUEST = 4;
    public static final int ACCOUNTING_RESPONSE = 5;
    public static final int STATUS_SERVER = 12;
    public static final int STATUS_CLIENT = 13;

    public static final int ATTRIBUTE_USER_NAME = 1;
    public static final int ATTRIBUTE_USER_PASSWORD = 2;
    public static final int ATTRIBUTE_CHAP_PASSWORD = 3;
    public static final int ATTRIBUTE_NAS_IP_ADDRESS = 4;
    public static final int ATTRIBUTE_NAS_PORT = 5;
    public static final int ATTRIBUTE_FILTER_ID = 11;
    public static final int ATTRIBUTE_REPLY_MESSAGE = 18;
    public static final int ATTRIBUTE_SESSION_TIMEOUT = 27;
    public static final int ATTRIBUTE_ACCT_STATUS_TYPE = 40;
    public static final int ATTRIBUTE_ACCT_INPUT_OCTETS = 42;
    public static final int ATTRIBUTE_ACCT_OUTPUT_OCTETS = 43;
    public static final int ATTRIBUTE_ACCT_SESSION_ID = 44;
    public static final int ATTRIBUTE_ACCT_SESSION_TIME = 46;
    public static final int ATTRIBUTE_CHAP_CHALLENGE = 60;
    public static final int ATTRIBUTE_MESSAGE_AUTHENTICATOR = 80;

    public static final int ACCT_STATUS_START = 1;
    public static final int ACCT_STATUS_STOP = 2;
    public static final int ACCT_STATUS_INTERIM_UPDATE = 3;

    public static final int HEADER_LENGTH = 20;
    public static final int AUTHENTICATOR_LENGTH = 16;
    public static final int MAX_PACKET_LENGTH = 4096;

    private RadiusProtocol() {
    }
}