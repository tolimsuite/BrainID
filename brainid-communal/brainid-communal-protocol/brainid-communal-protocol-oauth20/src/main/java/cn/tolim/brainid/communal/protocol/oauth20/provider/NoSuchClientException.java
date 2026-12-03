package cn.tolim.brainid.communal.protocol.oauth20.provider;

@SuppressWarnings("serial")
public class NoSuchClientException extends ClientRegistrationException {

    public NoSuchClientException(String msg) {
        super(msg);
    }

    public NoSuchClientException(String msg, Throwable cause) {
        super(msg, cause);
    }

}
