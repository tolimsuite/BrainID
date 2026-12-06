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

    public List<Roles> queryEffectiveRolesByUserIdAndInstId(@Param("userId") String userId,
                                                            @Param("instId") String instId);

    public List<Roles> queryRolesByIdsAndInstId(@Param("ids") List<String> ids,
                                                @Param("instId") String instId);

    public int updateHierarchy(@Param("roleId") String roleId,
                               @Param("instId") String instId,
                               @Param("parentId") String parentId,
                               @Param("codePath") String codePath);

    public int rebaseDescendantCodePaths(@Param("instId") String instId,
                                         @Param("oldPrefix") String oldPrefix,
                                         @Param("newPrefix") String newPrefix,
                                         @Param("roleId") String roleId);

    public int maxSubtreeDepth(@Param("instId") String instId,
                               @Param("prefix") String prefix,
                               @Param("roleId") String roleId);
}
