package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.apps.mapper.AppsJwtDetailsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsJwtDetailsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Repository
public class AppsJwtDetailsServiceImpl extends JpaServiceImpl<AppsJwtDetailsMapper, AppsJwtDetails, String> implements AppsJwtDetailsService {

    protected static final Cache<String, AppsJwtDetails> detailsCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .maximumSize(200000)
                    .build();


    @Override
    public AppsJwtDetails get(String id, boolean cached) {
        AppsJwtDetails details = null;
        if (cached) {
            details = detailsCache.getIfPresent(id);
            if (details == null) {
                details = getMapper().getAppDetails(id);
                detailsCache.put(id, details);
            }
        } else {
            details = getMapper().getAppDetails(id);
        }
        return details;
    }
}
