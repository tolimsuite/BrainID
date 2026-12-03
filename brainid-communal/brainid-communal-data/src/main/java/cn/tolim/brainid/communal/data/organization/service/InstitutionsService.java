package cn.tolim.brainid.communal.data.organization.service;

import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface InstitutionsService extends IJpaService<Institutions, String> {

    public Institutions findByDomain(String domain);


    @Override
    public Institutions get(String instIdOrDomain);

    void clearInstitutionsCache(String instIdOrDomain);
}
