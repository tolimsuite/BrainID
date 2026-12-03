package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface AppsFormBasedDetailsService extends IJpaService<AppsFormBasedDetails, String> {

    public AppsFormBasedDetails get(String id, boolean cached);
}
