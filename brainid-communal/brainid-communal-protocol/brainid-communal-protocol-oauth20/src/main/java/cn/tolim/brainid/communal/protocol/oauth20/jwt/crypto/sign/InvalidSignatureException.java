package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

public class InvalidSignatureException extends RuntimeException {
    private static final long serialVersionUID = 7078872206905207270L;

    public InvalidSignatureException(String message) {
        super(message);
    }
}
