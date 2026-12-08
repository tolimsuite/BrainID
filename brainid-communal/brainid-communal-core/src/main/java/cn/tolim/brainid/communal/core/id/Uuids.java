package cn.tolim.brainid.communal.core.id;

import java.security.SecureRandom;
import java.util.UUID;
import java.util.regex.Pattern;

public final class Uuids {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern HEX_PATTERN = Pattern.compile("[0-9a-fA-F]{32}");

    public static UUID v7() {
        long millis = System.currentTimeMillis();
        long msb = ((millis & 0xFFFFFFFFFFFFL) << 16) | 0x7000L | (RANDOM.nextLong() & 0x0FFFL);
        long lsb = (RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(msb, lsb);
    }

    public static String v7Hex() {
        return hex(v7());
    }

    public static String hex(UUID uuid) {
        return uuid.toString().replace("-", "");
    }

    public static UUID fromHex(String hex) {
        if (hex == null || !HEX_PATTERN.matcher(hex).matches()) {
            throw new IllegalArgumentException("hex must be 32 hexadecimal characters: " + hex);
        }
        return new UUID(
                Long.parseUnsignedLong(hex.substring(0, 16), 16),
                Long.parseUnsignedLong(hex.substring(16), 16));
    }

    private Uuids() {
    }
}