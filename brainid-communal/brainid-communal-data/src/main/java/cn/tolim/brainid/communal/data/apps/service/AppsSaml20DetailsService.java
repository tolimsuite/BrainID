package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface AppsSaml20DetailsService extends IJpaService<AppsSAML20Details, String> {

    public AppsSAML20Details get(String id, boolean cached);
}
