package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.regex.Pattern;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationItem(String code, DataRequest data) {

    private static final Pattern CODE = Pattern.compile("^[a-z][a-z0-9_.:-]{1,199}$");

    public AuthorizationItem {
        if (code == null || code.length() > 200 || !CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("code must match ^[a-z][a-z0-9_.:-]{1,199}$: " + code);
        }
    }

    public static AuthorizationItem of(String code) {
        return new AuthorizationItem(code, null);
    }
}
