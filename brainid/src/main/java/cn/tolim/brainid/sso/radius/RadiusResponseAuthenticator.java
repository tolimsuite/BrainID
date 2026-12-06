package cn.tolim.brainid.sso.radius;

import java.util.Arrays;
import java.util.List;

public final class RadiusResponseAuthenticator {

    private final RadiusDigest digest;
    private final RadiusPacketCodec codec = new RadiusPacketCodec();

    public RadiusResponseAuthenticator(RadiusDigest digest) {
        this.digest = digest;
    }

    public byte[] sign(byte[] sharedSecret, int code, int identifier,
                       byte[] requestAuthenticator, List<RadiusAttribute> attributes) {
        byte[] unsigned = codec.encode(code, identifier, new byte[16], attributes);
        byte[] hashInput = RadiusBytes.concat(
                Arrays.copyOfRange(unsigned, 0, 4),
                requestAuthenticator,
                Arrays.copyOfRange(unsigned, RadiusProtocol.HEADER_LENGTH, unsigned.length),
                sharedSecret);
        return codec.encode(code, identifier, digest.md5(hashInput), attributes);
    }
}