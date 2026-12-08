package cn.tolim.brainid.core.security.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface AccountRoleMapper {

    @Insert("insert into brainid_account_roles (account_id, role_id) values (#{accountId}, #{roleId})")
    int insert(@Param("accountId") long accountId, @Param("roleId") long roleId);
}