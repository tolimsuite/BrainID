package cn.tolim.brainid.communal.authentication.core.jwt;

import java.util.Locale;

public enum CongressAudience {

    MANAGEMENT,
    UC;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String ticketPrefix() {
        return key() + ":";
    }
}