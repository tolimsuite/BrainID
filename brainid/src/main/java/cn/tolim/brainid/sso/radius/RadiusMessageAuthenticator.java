package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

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
}