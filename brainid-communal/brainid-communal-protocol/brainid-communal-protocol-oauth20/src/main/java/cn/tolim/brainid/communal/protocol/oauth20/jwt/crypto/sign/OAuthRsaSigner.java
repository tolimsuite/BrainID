package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade.RsaPrivateKey;

public class OAuthRsaSigner implements Signer {

    static final String DEFAULT_ALGORITHM = RsaSignatureFacade.RS256;

    private final RsaPrivateKey key;
    private final String algorithm;

    public OAuthRsaSigner(String keyMaterial) {
        this(RsaSignatureFacade.readKeyPair(keyMaterial).privateKey(), DEFAULT_ALGORITHM);
    }

    public OAuthRsaSigner(byte[] keyMaterial) {
        this(RsaSignatureFacade.readKeyPair(keyMaterial).privateKey(), DEFAULT_ALGORITHM);
    }

    public OAuthRsaSigner(String keyMaterial, String algorithm) {
        this(readVerifiedPrivateKey(keyMaterial, algorithm), algorithm);
    }

    public OAuthRsaSigner(RsaPrivateKey key) {
        this(key, DEFAULT_ALGORITHM);
    }

    public OAuthRsaSigner(RsaPrivateKey key, String algorithm) {
        if (key == null) {
            throw new IllegalArgumentException("RSA private key handle must not be null");
        }
        this.key = key;
        this.algorithm = RsaSignatureFacade.canonicalAlgorithm(algorithm);
    }

    @Override
    public byte[] sign(byte[] bytes) {
        return RsaSignatureFacade.sign(key, algorithm, bytes);
    }

    @Override
    public String algorithm() {
        return algorithm;
    }

    private static RsaPrivateKey readVerifiedPrivateKey(String keyMaterial, String algorithm) {
        RsaSignatureFacade.canonicalAlgorithm(algorithm);
        return RsaSignatureFacade.readKeyPair(keyMaterial).privateKey();
    }
}
