package cn.tolim.brainid.communal.crypto.codec;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class BytesUtils {

    public static String bytes2String(byte[] bytesArray) {
        if (bytesArray == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        return new String(bytesArray, StandardCharsets.ISO_8859_1);
    }

    public static byte[] toByteArray(InputStream input) throws IOException {
        if (input == null) {
            throw new IllegalArgumentException("Input stream must not be null");
        }
        return input.readAllBytes();
    }
}
