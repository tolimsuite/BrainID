package cn.tolim.brainid.protocol.oauth2.security;

import java.util.regex.Pattern;

import cn.dev33.satoken.config.SaTokenConfig;

public record SaTokenSettings(
        String tokenName,
        boolean readCookie,
        boolean readHeader,
        boolean readBody,
        String tokenPrefix) {

    private static final Pattern TOKEN_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]+");

    public SaTokenSettings {
        if (tokenName == null || !TOKEN_NAME_PATTERN.matcher(tokenName).matches()) {
            throw new IllegalArgumentException(
                    "tokenName must match " + TOKEN_NAME_PATTERN.pattern() + " but was " + tokenName);
        }
        tokenPrefix = tokenPrefix == null ? "" : tokenPrefix;
    }

    public static SaTokenSettings from(String tokenName, SaTokenConfig config) {
        return new SaTokenSettings(
                tokenName,
                Boolean.TRUE.equals(config.getIsReadCookie()),
                Boolean.TRUE.equals(config.getIsReadHeader()),
                Boolean.TRUE.equals(config.getIsReadBody()),
                config.getTokenPrefix());
    }

    public static SaTokenSettings defaults() {
        return new SaTokenSettings("satoken", true, true, true, "");
    }
}