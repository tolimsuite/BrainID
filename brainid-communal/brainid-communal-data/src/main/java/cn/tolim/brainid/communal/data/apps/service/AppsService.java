package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.UserApps;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface AppsService extends IJpaService<Apps, String> {

    public boolean insertApp(Apps app);

    public boolean updateApp(Apps app);

    public boolean updateExtendAttr(Apps app);

    public List<UserApps> queryMyApps(UserApps userApplications);

    public void put(String appId, Apps appDetails);

    public Apps get(String appId, boolean cached);

    public void invalidate(String appId);

}
