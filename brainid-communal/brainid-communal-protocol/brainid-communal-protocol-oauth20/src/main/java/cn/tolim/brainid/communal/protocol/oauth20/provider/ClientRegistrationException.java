package cn.tolim.brainid.communal.protocol.oauth20.provider;

@SuppressWarnings("serial")
public class ClientRegistrationException extends RuntimeException {

    public ClientRegistrationException(String msg) {
        super(msg);
    }

    public ClientRegistrationException(String msg, Throwable cause) {
        super(msg, cause);
    }

}
