package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

public class InMemoryAuthorizationCodeServices extends RandomValueAuthorizationCodeServices {
    protected static final Cache<String, OAuth2Authentication> authorizationCodeStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(3, TimeUnit.MINUTES)
                    .build();

    @Override
    protected void store(String code, OAuth2Authentication authentication) {
        authorizationCodeStore.put(code, authentication);
    }

    @Override
    public OAuth2Authentication remove(String code) {
        return authorizationCodeStore.asMap().remove(code);
    }

}
