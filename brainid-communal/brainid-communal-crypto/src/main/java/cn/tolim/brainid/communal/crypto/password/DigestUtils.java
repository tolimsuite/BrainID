package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;

public final class DigestUtils {

    public static String digestBase64(String simple, String algorithm) {
        return Base64Utils.encodeBase64(digestBytes(simple, algorithm));
    }

    public static String digestBase64Url(String simple, String algorithm) {
        return Base64Utils.base64UrlEncode(digestBytes(simple, algorithm));
    }

    public static String md5B64(String simple) {
        return digestBase64(simple, Algorithm.MD5);
    }

    public static String shaB64(String simple) {
        return digestBase64(simple, Algorithm.SHA);
    }

    public static String sha1B64(String simple) {
        return digestBase64(simple, Algorithm.SHA1);
    }

    public static String sha256B64(String simple) {
        return digestBase64(simple, Algorithm.SHA256);
    }

    public static String sha384B64(String simple) {
        return digestBase64(simple, Algorithm.SHA384);
    }

    public static String sha512B64(String simple) {
        return digestBase64(simple, Algorithm.SHA512);
    }

    public static String digestHex(String simple, String algorithm) {
        return HexUtils.bytes2HexString(digestBytes(simple, algorithm));
    }

    public static String digestHex(byte[] simpleBytes, String algorithm) {
        return HexUtils.bytes2HexString(CryptoFacade.digest(algorithm, simpleBytes));
    }

    private static byte[] digestBytes(String simple, String algorithm) {
        if (simple == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        return CryptoFacade.digest(algorithm, simple.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public static String md5Hex(String simple) {
        return digestHex(simple, Algorithm.MD5);
    }

    public static String shaHex(String simple) {
        return digestHex(simple, Algorithm.SHA);
    }

    public static String sha1Hex(String simple) {
        return digestHex(simple, Algorithm.SHA1);
    }

    public static String sha256Hex(String simple) {
        return digestHex(simple, Algorithm.SHA256);
    }

    public static String sha384Hex(String simple) {
        return digestHex(simple, Algorithm.SHA384);
    }

    public static String sha512Hex(String simple) {
        return digestHex(simple, Algorithm.SHA512);
    }

    public final class Algorithm {

        public static final String MD5 = "MD5";
        public static final String SHA = "SHA";
        public static final String SHA1 = "SHA-1";
        public static final String SHA256 = "SHA-256";
        public static final String SHA384 = "SHA-384";
        public static final String SHA512 = "SHA-512";

        public static final String Base64 = "Base64";

    }

}
