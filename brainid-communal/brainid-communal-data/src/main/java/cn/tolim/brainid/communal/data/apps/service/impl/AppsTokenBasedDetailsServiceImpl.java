package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.apps.mapper.AppsTokenBasedDetailsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsTokenBasedDetailsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Repository
public class AppsTokenBasedDetailsServiceImpl extends JpaServiceImpl<AppsTokenBasedDetailsMapper, AppsTokenBasedDetails, String> implements AppsTokenBasedDetailsService {

    protected static final Cache<String, AppsTokenBasedDetails> detailsCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .maximumSize(200000)
                    .build();

    @Override
    public AppsTokenBasedDetails get(String id, boolean cached) {
        AppsTokenBasedDetails details = null;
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
