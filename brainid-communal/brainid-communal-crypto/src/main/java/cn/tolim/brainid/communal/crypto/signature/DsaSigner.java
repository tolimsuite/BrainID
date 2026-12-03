package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.rsa.KeyPairType;

public final class DsaSigner implements ISigner {

    public static final KeyPairType KEY_ALGORITHM = KeyPairType.DSA;

    public static final String SIGNATURE_ALGORITHM = "SHA256withDSA";

    private static CryptoUnavailableException unavailable() {
        return new CryptoUnavailableException(
                "DSA is prohibited and is not available through spissatus4j");
    }

    @Override
    public byte[] sign(byte[] dataBytes, byte[] privateKeyByte) throws Exception {
        throw unavailable();
    }

    @Override
    public String signB64(String data, String privateKey) throws Exception {
        throw unavailable();
    }

    @Override
    public boolean verify(byte[] dataBytes, byte[] publicKeyBytes, byte[] signBytes)
            throws Exception {
        throw unavailable();
    }

    @Override
    public boolean verifyB64(String data, String publicKey, String sign) throws Exception {
        throw unavailable();
    }
}
