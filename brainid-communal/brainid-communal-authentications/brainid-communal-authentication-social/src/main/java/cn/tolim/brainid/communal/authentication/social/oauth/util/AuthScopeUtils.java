package cn.tolim.brainid.communal.authentication.social.oauth.util;

import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthScope;

import java.util.Arrays;
import java.util.List;

public final class AuthScopeUtils {

    private AuthScopeUtils() {
    }

    public static List<String> getDefaultScopes(AuthScope[] scopes) {
        if (scopes == null || scopes.length == 0) {
            return List.of();
        }
        return Arrays.stream(scopes)
                .filter(AuthScope::isDefault)
                .map(AuthScope::getScope)
                .toList();
    }

    public static List<String> getScopes(AuthScope... scopes) {
        if (scopes == null || scopes.length == 0) {
            return List.of();
        }
        return Arrays.stream(scopes).map(AuthScope::getScope).toList();
    }
}
