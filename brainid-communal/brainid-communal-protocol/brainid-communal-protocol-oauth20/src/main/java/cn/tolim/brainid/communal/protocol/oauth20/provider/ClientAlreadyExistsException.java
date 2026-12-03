package cn.tolim.brainid.communal.protocol.oauth20.provider;

@SuppressWarnings("serial")
public class ClientAlreadyExistsException extends ClientRegistrationException {

    public ClientAlreadyExistsException(String msg) {
        super(msg);
    }

    public ClientAlreadyExistsException(String msg, Throwable cause) {
        super(msg, cause);
    }

}
