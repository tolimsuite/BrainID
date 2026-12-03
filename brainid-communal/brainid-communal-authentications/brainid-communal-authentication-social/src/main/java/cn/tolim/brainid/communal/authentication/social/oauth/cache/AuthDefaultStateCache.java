package cn.tolim.brainid.communal.authentication.social.oauth.cache;

public enum AuthDefaultStateCache implements AuthStateCache {

    INSTANCE;

    private final AuthCache authCache;

    AuthDefaultStateCache() {
        this.authCache = new AuthDefaultCache();
    }

    @Override
    public void cache(String key, String value) {
        authCache.set(key, value);
    }

    @Override
    public String get(String key) {
        return authCache.get(key);
    }

    @Override
    public boolean containsKey(String key) {
        return authCache.containsKey(key);
    }

    @Override
    public void expire(String key) {
        authCache.expire(key);
    }
}
