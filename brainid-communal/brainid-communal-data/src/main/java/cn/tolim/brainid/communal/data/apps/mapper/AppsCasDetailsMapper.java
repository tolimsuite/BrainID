package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface AppsCasDetailsMapper extends IJpaMapper<AppsCasDetails, String> {

    public AppsCasDetails getAppDetails(String id);
}
