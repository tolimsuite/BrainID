package cn.tolim.brainid.communal.data.apps.service;

import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface AppsTokenBasedDetailsService extends IJpaService<AppsTokenBasedDetails, String> {

    public AppsTokenBasedDetails get(String id, boolean cached);
}
