package cn.tolim.brainid.communal.data.organization.mapper;

import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import org.apache.ibatis.annotations.Update;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface OrganizationsMapper extends IJpaMapper<Organizations, String> {

    public List<Organizations> queryOrgs(Organizations organization);

    @Update("update brainid_organizations set codepath = #{codePath} , namepath = #{namePath} where id = #{id}")
    boolean updateNamePath(Organizations organization);
}
