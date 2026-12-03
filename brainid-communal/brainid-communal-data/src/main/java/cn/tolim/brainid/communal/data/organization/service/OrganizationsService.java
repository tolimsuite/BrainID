package cn.tolim.brainid.communal.data.organization.service;

import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;


public interface OrganizationsService extends IJpaService<Organizations, String> {

    public void saveOrUpdate(Organizations organization);

    public List<Organizations> queryOrgs(Organizations organization);

    public boolean delete(Organizations organization);

    public void reorgNamePath(String instId);

}
