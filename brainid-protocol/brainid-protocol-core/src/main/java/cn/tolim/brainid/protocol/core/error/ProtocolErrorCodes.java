package cn.tolim.brainid.protocol.core.error;

public final class ProtocolErrorCodes {

    public static final String CLIENT_CONFIG_NOT_FOUND = "PROTOCOL_CLIENT_CONFIG_NOT_FOUND";
    public static final String INVALID_CLIENT_CONFIG = "PROTOCOL_CLIENT_CONFIG_INVALID";
    public static final String REQUEST_INVALID = "PROTOCOL_REQUEST_INVALID";
    public static final String REQUEST_EXPIRED = "PROTOCOL_REQUEST_EXPIRED";
    public static final String TICKET_INVALID = "PROTOCOL_TICKET_INVALID";
    public static final String UNSUPPORTED_PROTOCOL = "PROTOCOL_UNSUPPORTED";

    private ProtocolErrorCodes() {
    }
}