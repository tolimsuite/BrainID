package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface AppsTokenBasedDetailsMapper extends IJpaMapper<AppsTokenBasedDetails, String> {

    public AppsTokenBasedDetails getAppDetails(String id);
}
