package cn.tolim.brainid.communal.sensitive.mask;

public final class Masking {

    public static String mask(MaskType type, String value) {
        if (type == null) {
            throw new IllegalArgumentException("mask type must not be null");
        }
        if (value == null || value.isBlank()) {
            return value;
        }
        return switch (type) {
            case EMAIL -> maskEmail(value);
            case PHONE -> maskPhone(value);
            case NAME -> maskName(value);
            case ID_CARD -> maskIdCard(value);
        };
    }

    public static String email(String value) {
        return mask(MaskType.EMAIL, value);
    }

    public static String phone(String value) {
        return mask(MaskType.PHONE, value);
    }

    public static String name(String value) {
        return mask(MaskType.NAME, value);
    }

    public static String idCard(String value) {
        return mask(MaskType.ID_CARD, value);
    }

    private static String maskEmail(String value) {
        int at = value.lastIndexOf('@');
        if (at < 0) {
            return maskedLeading(value);
        }
        return maskedLeading(value.substring(0, at)) + value.substring(at);
    }

    // A lead of one character or less would be fully revealed by keeping its first character.
    private static String maskedLeading(String value) {
        if (codePointCount(value) < 2) {
            return "***";
        }
        return firstCodePoints(value, 1) + "***";
    }

    // Fewer than eight characters cannot keep three leading and four trailing characters without exposing the whole value.
    private static String maskPhone(String value) {
        int length = codePointCount(value);
        if (length < 8) {
            return stars(length);
        }
        return firstCodePoints(value, 3) + stars(length - 7) + lastCodePoints(value, 4);
    }

    private static String maskName(String value) {
        int length = codePointCount(value);
        if (length == 1) {
            return "*";
        }
        return firstCodePoints(value, 1) + stars(length - 1);
    }

    // Fewer than five characters cannot keep a four-character suffix without exposing the whole value.
    private static String maskIdCard(String value) {
        int length = codePointCount(value);
        if (length < 5) {
            return stars(length);
        }
        if (length <= 10) {
            return stars(length - 4) + lastCodePoints(value, 4);
        }
        return firstCodePoints(value, 6) + stars(length - 10) + lastCodePoints(value, 4);
    }

    private static String stars(int count) {
        return "*".repeat(count);
    }

    private static int codePointCount(String value) {
        return value.codePointCount(0, value.length());
    }

    private static String firstCodePoints(String value, int count) {
        return value.substring(0, value.offsetByCodePoints(0, count));
    }

    private static String lastCodePoints(String value, int count) {
        return value.substring(value.offsetByCodePoints(value.length(), -count));
    }

    private Masking() {
    }
}