package cn.tolim.brainid.core.security.persistence;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

public interface RoleMapper extends BaseMapper<RoleEntity> {

    @Select("""
            select distinct r.id, r.code, r.name, r.status, r.version, r.created_at, r.updated_at
              from brainid_roles r
              join brainid_account_roles ar on ar.role_id = r.id
             where ar.account_id = #{accountId}
               and r.status = #{status}
             order by r.code
            """)
    @Results(id = "roleEntity", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "code", property = "code"),
            @Result(column = "name", property = "name"),
            @Result(column = "status", property = "status"),
            @Result(column = "version", property = "version"),
            @Result(column = "created_at", property = "createdAt"),
            @Result(column = "updated_at", property = "updatedAt")
    })
    List<RoleEntity> selectByAccountId(@Param("accountId") long accountId, @Param("status") String status);
}