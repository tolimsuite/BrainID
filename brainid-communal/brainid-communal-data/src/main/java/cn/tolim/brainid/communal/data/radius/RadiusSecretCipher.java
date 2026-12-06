package cn.tolim.brainid.communal.data.radius;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

// The OAuth RADIUS listener decrypts stored secrets with this purpose and AAD, so management writes must match.
public final class RadiusSecretCipher {

    private static final String PURPOSE = "radius-client-secret";
    private static final String AAD_PREFIX = "brainid:radius-client-secret:v1:";

    private RadiusSecretCipher() {
    }

    public static byte[] encrypt(byte[] keyMaterial, String clientName, byte[] secret) {
        return CryptoFacade.encrypt(PURPOSE, keyMaterial, secret, AAD_PREFIX + clientName);
    }

    public static byte[] decrypt(byte[] keyMaterial, String clientName, byte[] ciphertext) {
        return CryptoFacade.decrypt(PURPOSE, keyMaterial, ciphertext, AAD_PREFIX + clientName);
    }
}