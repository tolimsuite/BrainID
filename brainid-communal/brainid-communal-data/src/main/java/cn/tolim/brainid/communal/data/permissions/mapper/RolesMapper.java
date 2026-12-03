package cn.tolim.brainid.communal.data.permissions.mapper;

import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface RolesMapper extends IJpaMapper<Roles, String> {

    public List<Roles> queryDynamicRoles(Roles groups);

    @Deprecated
    public List<Roles> queryRolesByUserId(String userId);

    public List<Roles> queryRolesByUserIdAndInstId(@Param("userId") String userId,
                                                   @Param("instId") String instId);
}
