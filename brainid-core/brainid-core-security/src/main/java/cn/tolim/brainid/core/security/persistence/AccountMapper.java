package cn.tolim.brainid.core.security.persistence;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface AccountMapper {

    @Select("select exists(select 1 from brainid_accounts where id = #{accountId})")
    boolean existsById(@Param("accountId") long accountId);
}