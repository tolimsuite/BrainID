package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface AppsJwtDetailsMapper extends IJpaMapper<AppsJwtDetails, String> {

    public AppsJwtDetails getAppDetails(String id);
}
