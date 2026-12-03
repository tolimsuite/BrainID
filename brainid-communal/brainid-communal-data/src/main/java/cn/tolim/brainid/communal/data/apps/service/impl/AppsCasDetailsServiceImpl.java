package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.apps.mapper.AppsCasDetailsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Repository
public class AppsCasDetailsServiceImpl extends JpaServiceImpl<AppsCasDetailsMapper, AppsCasDetails, String> implements AppsCasDetailsService {

    protected static final Cache<String, AppsCasDetails> detailsCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .maximumSize(200000)
                    .build();

    @Override
    public AppsCasDetails get(String id, boolean cached) {
        AppsCasDetails details = null;
        if (cached) {
            details = detailsCache.getIfPresent(id);
            if (details == null) {
                details = getMapper().getAppDetails(id);
                if (details != null) {
                    detailsCache.put(id, details);
                }
            }
        } else {
            details = getMapper().getAppDetails(id);
        }
        return details;
    }
}
