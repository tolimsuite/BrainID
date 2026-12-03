package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface AppsJwtDetailsService extends IJpaService<AppsJwtDetails, String> {

    public AppsJwtDetails get(String id, boolean cached);
}
