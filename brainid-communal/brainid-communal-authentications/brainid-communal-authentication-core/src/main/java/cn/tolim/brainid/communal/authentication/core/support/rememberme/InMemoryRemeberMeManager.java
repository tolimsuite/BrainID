package cn.tolim.brainid.communal.authentication.core.support.rememberme;

import cn.tolim.brainid.communal.core.constant.web.ConstsTimeInterval;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

public class InMemoryRemeberMeManager extends AbstractRemeberMeManager {

    protected static final Cache<String, RemeberMe> remeberMeStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(ConstsTimeInterval.TWO_WEEK, TimeUnit.SECONDS)
                    .build();

    @Override
    public void save(RemeberMe remeberMe) {
        remeberMeStore.put(remeberMe.getUsername(), remeberMe);
    }

    @Override
    public void update(RemeberMe remeberMe) {
        remeberMeStore.put(remeberMe.getUsername(), remeberMe);
    }

    @Override
    public RemeberMe read(RemeberMe remeberMe) {
        return remeberMeStore.getIfPresent(remeberMe.getUsername());
    }

    @Override
    public void remove(String username) {
        remeberMeStore.invalidate(username);
    }

}
