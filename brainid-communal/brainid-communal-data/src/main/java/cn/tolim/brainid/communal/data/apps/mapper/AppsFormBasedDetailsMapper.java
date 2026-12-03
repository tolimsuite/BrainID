package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface AppsFormBasedDetailsMapper extends IJpaMapper<AppsFormBasedDetails, String> {

    public AppsFormBasedDetails getAppDetails(String id);
}
