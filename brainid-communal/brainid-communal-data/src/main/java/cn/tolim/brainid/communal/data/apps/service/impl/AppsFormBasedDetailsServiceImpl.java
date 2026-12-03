package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.apps.mapper.AppsFormBasedDetailsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Repository
public class AppsFormBasedDetailsServiceImpl extends JpaServiceImpl<AppsFormBasedDetailsMapper, AppsFormBasedDetails, String> implements AppsFormBasedDetailsService {

    protected static final Cache<String, AppsFormBasedDetails> detailsCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .maximumSize(200000)
                    .build();

    @Override
    public AppsFormBasedDetails get(String id, boolean cached) {
        AppsFormBasedDetails details = null;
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
