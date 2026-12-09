package cn.tolim.brainid.communal.core.text;

import java.util.Locale;

public final class Texts {

    public static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }

    public static String lowercaseOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip().toLowerCase(Locale.ROOT);
    }

    private Texts() {
    }
}