package cn.tolim.brainid.communal.data.idm.privacy;

import java.util.Locale;

public enum GdprRequestType {

    EXPORT,
    DELETE;

    public static GdprRequestType of(String value) {
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unknown GDPR request type: " + value, exception);
        }
    }
}