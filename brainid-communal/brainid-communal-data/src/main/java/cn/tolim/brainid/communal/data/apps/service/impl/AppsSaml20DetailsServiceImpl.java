package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.mapper.AppsSaml20DetailsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.concurrent.TimeUnit;

@Repository
public class AppsSaml20DetailsServiceImpl extends JpaServiceImpl<AppsSaml20DetailsMapper, AppsSAML20Details, String> implements AppsSaml20DetailsService {

    protected static final Cache<String, AppsSAML20Details> detailsCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .maximumSize(200000)
                    .build();

    @Override
    public AppsSAML20Details get(String id, boolean cached) {
        AppsSAML20Details details = null;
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
