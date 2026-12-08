package cn.tolim.brainid.core.security.persistence;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

public interface PermissionMapper extends BaseMapper<PermissionEntity> {

    @Select("""
            select distinct p.id, p.code, p.name, p.resource, p.action, p.version, p.created_at, p.updated_at
              from brainid_permissions p
              join brainid_role_permissions rp on rp.permission_id = p.id
              join brainid_roles r on r.id = rp.role_id
              join brainid_account_roles ar on ar.role_id = r.id
             where ar.account_id = #{accountId}
               and r.status = #{status}
             order by p.code
            """)
    @Results(id = "permissionEntity", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "code", property = "code"),
            @Result(column = "name", property = "name"),
            @Result(column = "resource", property = "resource"),
            @Result(column = "action", property = "action"),
            @Result(column = "version", property = "version"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt")
    })
    List<PermissionEntity> selectByAccountId(@Param("accountId") long accountId, @Param("status") String status);
}