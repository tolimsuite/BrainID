package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;

public final class ReciprocalUtilsV1 {

    private ReciprocalUtilsV1() {
    }

    public static String decoder(byte[] ciphersBytes, String secretKey, String algorithm) {
        throw unavailable();
    }

    public static String decoderHex(String ciphers, String secretKey, String algorithm) {
        throw unavailable();
    }

    public static String decoderHex(String ciphers, String secretKey) {
        throw unavailable();
    }

    public static String aesDecoder(String ciphers, String secretKey) {
        throw unavailable();
    }

    private static CryptoUnavailableException unavailable() {
        return new CryptoUnavailableException(
                "Legacy DESede reciprocal values are read-only and cannot be decoded; "
                        + "migrate them to ReciprocalUtils AES-GCM");
    }

    public final class Algorithm {
        public static final String DES = "DES";
        public static final String DESede = "DESede";
        public static final String Blowfish = "Blowfish";
        public static final String AES = "AES";
    }
}
