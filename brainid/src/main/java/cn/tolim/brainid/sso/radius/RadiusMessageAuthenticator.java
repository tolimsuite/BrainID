package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

import java.util.List;

public final class RadiusMessageAuthenticator {

    private final RadiusDigest digest;
    private final RadiusPacketCodec codec = new RadiusPacketCodec();

    public RadiusMessageAuthenticator(RadiusDigest digest) {
        this.digest = digest;
    }

    public boolean verify(byte[] sharedSecret, byte[] datagram, byte[] received) {
        return CryptoFacade.constantTimeEquals(compute(sharedSecret, datagram), received);
    }

    public byte[] compute(byte[] sharedSecret, byte[] datagram) {
        return digest.hmacMd5(sharedSecret, codec.zeroMessageAuthenticator(datagram));
    }

    // RFC 3579 section 3.2 covers responses with the request authenticator in the header field.
    public byte[] computeForResponse(byte[] sharedSecret, int code, int identifier,
                                     byte[] requestAuthenticator,
                                     List<RadiusAttribute> attributesWithZeroedAuthenticator) {
        return digest.hmacMd5(sharedSecret, codec.encode(code, identifier, requestAuthenticator,
                attributesWithZeroedAuthenticator));
    }
}