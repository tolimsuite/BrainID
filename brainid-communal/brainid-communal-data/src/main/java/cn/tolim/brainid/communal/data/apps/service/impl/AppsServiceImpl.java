package cn.tolim.brainid.communal.data.apps.service.impl;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.UserApps;
import cn.tolim.brainid.communal.data.apps.mapper.AppsMapper;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Repository
public class AppsServiceImpl extends JpaServiceImpl<AppsMapper, Apps, String> implements AppsService {
    public static final String MGPT_APP_ID = "622076759805923328";

    public static final String DETAIL_SUFFIX = "_detail";

    protected static final Cache<String, Apps> detailsCacheStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(30, TimeUnit.MINUTES)
                    .build();

    @Override
    public boolean insertApp(Apps app) {
        return ((AppsMapper) super.getMapper()).insertApp(app) > 0;
    }

    ;

    @Override
    public boolean updateApp(Apps app) {
        return ((AppsMapper) super.getMapper()).updateApp(app) > 0;
    }

    ;

    @Override
    public boolean updateExtendAttr(Apps app) {
        return ((AppsMapper) super.getMapper()).updateExtendAttr(app) > 0;
    }

    @Override
    public List<UserApps> queryMyApps(UserApps userApplications) {
        return getMapper().queryMyApps(userApplications);
    }

    @Override
    public void put(String appId, Apps appDetails) {
        detailsCacheStore.put(appId + DETAIL_SUFFIX, appDetails);
    }

    @Override
    public void invalidate(String appId) {
        detailsCacheStore.invalidate(appId + DETAIL_SUFFIX);
    }

    @Override
    public Apps get(String appId, boolean cached) {
        if (StringUtils.isNotBlank(appId)
                && "brainid_mgpt".equalsIgnoreCase(appId)) {
            appId = MGPT_APP_ID;
        }
        Apps appDetails = null;
        if (cached) {
            appDetails = detailsCacheStore.getIfPresent(appId + DETAIL_SUFFIX);
            // Caffeine rejects null values, so a missing app must not be cached.
            if (appDetails == null) {
                appDetails = this.get(appId);
                if (appDetails != null) {
                    detailsCacheStore.put(appId + DETAIL_SUFFIX, appDetails);
                }
            }
        } else {
            appDetails = this.get(appId);
        }
        return appDetails;
    }

}
