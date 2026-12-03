package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.UserApps;
import org.apache.ibatis.annotations.Update;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface AppsMapper extends IJpaMapper<Apps, String> {

    public int insertApp(Apps app);

    public int updateApp(Apps app);

    @Update("update brainid_apps set extendattr=#{extendAttr} where id = #{id}")
    public int updateExtendAttr(Apps app);


    public List<UserApps> queryMyApps(UserApps userApplications);
}
