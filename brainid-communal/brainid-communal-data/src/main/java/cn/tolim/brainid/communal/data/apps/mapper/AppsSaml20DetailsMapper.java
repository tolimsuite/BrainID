package cn.tolim.brainid.communal.data.apps.mapper;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface AppsSaml20DetailsMapper extends IJpaMapper<AppsSAML20Details, String> {

    public AppsSAML20Details getAppDetails(String id);
}
