package cn.tolim.brainid.platform.sdk.oidc.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record OidcUserInfo(Map<String, Object> claims) {

    public OidcUserInfo {
        if (claims == null) {
            throw new IllegalArgumentException("claims are required");
        }
        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    public String subject() {
        return stringClaim("sub");
    }

    public String userId() {
        return stringClaim("userId");
    }

    public String username() {
        String value = stringClaim("user");
        if (value == null) {
            value = stringClaim("username");
        }
        if (value == null) {
            value = stringClaim("preferred_username");
        }
        return value;
    }

    public String displayName() {
        String value = stringClaim("displayName");
        return value != null ? value : stringClaim("name");
    }

    public String email() {
        return stringClaim("email");
    }

    public String departmentId() {
        return stringClaim("departmentId");
    }

    public String institution() {
        return stringClaim("institution");
    }

    public String sessionId() {
        return stringClaim("online_ticket");
    }

    public Object claim(String name) {
        return claims.get(name);
    }

    public String stringClaim(String name) {
        Object value = claims.get(name);
        return value == null ? null : value.toString();
    }
}
