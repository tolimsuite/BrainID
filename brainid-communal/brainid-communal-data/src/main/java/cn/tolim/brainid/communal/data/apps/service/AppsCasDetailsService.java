package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface AppsCasDetailsService extends IJpaService<AppsCasDetails, String> {

    public AppsCasDetails get(String id, boolean cached);
}
