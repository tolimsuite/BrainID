package cn.tolim.brainid.communal.crypto.codec;

import java.util.HexFormat;

public final class HexUtils {

    private static final HexFormat HEX = HexFormat.of();

    public static String hex2String(byte[] b) {
        return bytes2HexString(b);
    }

    public static String bytes2HexString(byte[] raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        return HEX.formatHex(raw);
    }

    public static byte[] hex2Bytes(char[] hex) {
        if (hex == null) {
            throw new IllegalArgumentException("Hex characters must not be null");
        }
        return hex2Bytes(new String(hex));
    }

    public static byte[] hex2Bytes(String hex) {
        if (hex == null || (hex.length() & 1) != 0) {
            throw new IllegalArgumentException("Hex string must contain an even number of characters");
        }
        return HEX.parseHex(hex);
    }
}
