package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;

import java.util.HashMap;
import java.util.Map;

public final class MemoryAuthStateCache implements AuthStateCache {

    private final Map<String, String> entries = new HashMap<>();

    @Override
    public void cache(String key, String value) {
        entries.put(key, value);
    }

    @Override
    public String get(String key) {
        return entries.get(key);
    }

    @Override
    public boolean containsKey(String key) {
        return entries.containsKey(key);
    }

    @Override
    public void expire(String key) {
        entries.remove(key);
    }
}
