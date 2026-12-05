package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade.RsaPublicKey;

public class RsaVerifier implements SignatureVerifier {

    private final RsaPublicKey key;
    private final String algorithm;

    public RsaVerifier(String keyMaterial) {
        this(RsaSignatureFacade.readPublicKey(keyMaterial), OAuthRsaSigner.DEFAULT_ALGORITHM);
    }

    public RsaVerifier(byte[] keyMaterial) {
        this(RsaSignatureFacade.readPublicKey(keyMaterial), OAuthRsaSigner.DEFAULT_ALGORITHM);
    }

    public RsaVerifier(byte[] keyMaterial, String algorithm) {
        this(RsaSignatureFacade.readPublicKey(keyMaterial), algorithm);
    }

    public RsaVerifier(String keyMaterial, String algorithm) {
        this(readVerifiedPublicKey(keyMaterial, algorithm), algorithm);
    }

    public RsaVerifier(RsaPublicKey key) {
        this(key, OAuthRsaSigner.DEFAULT_ALGORITHM);
    }

    public RsaVerifier(RsaPublicKey key, String algorithm) {
        if (key == null) {
            throw new IllegalArgumentException("RSA public key handle must not be null");
        }
        this.key = key;
        this.algorithm = RsaSignatureFacade.canonicalAlgorithm(algorithm);
    }

    @Override
    public void verify(byte[] content, byte[] sig) {
        if (!RsaSignatureFacade.verify(key, algorithm, content, sig)) {
            throw new InvalidSignatureException("RSA Signature did not match content");
        }
    }

    @Override
    public String algorithm() {
        return algorithm;
    }

    private static RsaPublicKey readVerifiedPublicKey(String keyMaterial, String algorithm) {
        RsaSignatureFacade.canonicalAlgorithm(algorithm);
        return RsaSignatureFacade.readPublicKey(keyMaterial);
    }
}
