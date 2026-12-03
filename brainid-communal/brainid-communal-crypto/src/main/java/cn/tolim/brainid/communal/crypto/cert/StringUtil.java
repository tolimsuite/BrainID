package cn.tolim.brainid.communal.crypto.cert;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class StringUtil {

    public static StringBuilder toHex(Object obj, int groupSize, String separator) {
        if (groupSize < 0) {
            throw new IllegalArgumentException("Group size must be >= 0");
        }
        BigInteger bigInt;
        if (obj instanceof BigInteger value) {
            bigInt = value;
        } else if (obj instanceof byte[] bytes) {
            bigInt = new BigInteger(1, bytes);
        } else {
            throw new IllegalArgumentException("Cannot convert " + obj + " to a hex string");
        }

        StringBuilder result = new StringBuilder(bigInt.toString(16).toUpperCase(Locale.ENGLISH));
        if (groupSize != 0) {
            int padding = groupSize - (result.length() % groupSize);
            if (padding != groupSize) {
                for (int i = 0; i < padding; i++) {
                    result.insert(0, '0');
                }
            }
        }
        if (result.length() > groupSize && !separator.isEmpty()) {
            for (int i = groupSize; i < result.length(); i += groupSize + separator.length()) {
                result.insert(i, separator);
            }
        }
        return result;
    }

    public static InputStream String2InputStream(String str) {
        return new ByteArrayInputStream(str.getBytes(StandardCharsets.UTF_8));
    }

    public static String inputStream2String(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }
}
