package cn.tolim.brainid.communal.authentication.otp.algorithm;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Random;

public class OtpSecret {

    private static final Random rand = new SecureRandom();

    public static final byte[] generate() {
        int size = 20;
        byte[] b = new byte[size];
        rand.nextBytes(b);
        return Arrays.copyOf(b, size);
    }

    public static final byte[] generate(String crypto) {
        if ("HmacSHA1".equalsIgnoreCase(crypto) || "HMAC-SHA-1".equalsIgnoreCase(crypto)) {
            return generate();
        }
        if ("HmacSHA256".equalsIgnoreCase(crypto) || "HMAC-SHA-256".equalsIgnoreCase(crypto)) {
            return generate32();
        }
        if ("HmacSHA512".equalsIgnoreCase(crypto) || "HMAC-SHA-512".equalsIgnoreCase(crypto)) {
            return generate64();
        }
        return generate();
    }

    public static final byte[] generate32() {
        int size = 32;
        byte[] b = new byte[size];
        rand.nextBytes(b);
        return Arrays.copyOf(b, size);
    }

    public static final byte[] generate64() {
        int size = 64;
        byte[] b = new byte[size];
        rand.nextBytes(b);
        return Arrays.copyOf(b, size);
    }

}
