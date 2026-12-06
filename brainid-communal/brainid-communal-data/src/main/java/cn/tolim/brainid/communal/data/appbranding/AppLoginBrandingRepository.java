package cn.tolim.brainid.communal.data.appbranding;

import java.util.Optional;

public interface AppLoginBrandingRepository {

    Optional<AppLoginBranding> find(String instId, String appId);

    Optional<AppLoginBranding> findByAppId(String appId);

    void upsert(AppLoginBranding branding);
}