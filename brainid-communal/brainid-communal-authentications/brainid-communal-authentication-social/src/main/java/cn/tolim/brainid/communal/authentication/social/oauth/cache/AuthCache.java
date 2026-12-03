package cn.tolim.brainid.communal.authentication.social.oauth.cache;

public interface AuthCache {

    void set(String key, String value);

    String get(String key);

    boolean containsKey(String key);

    void expire(String key);
}
