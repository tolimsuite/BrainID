package cn.tolim.brainid.sso.radius;

public final class RadiusPacketFormatException extends RuntimeException {

    private static final long serialVersionUID = 2365074095052085598L;

    public RadiusPacketFormatException(String message) {
        super(message);
    }
}