package cn.tolim.brainid.core.lifecycle.persistence;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

public interface PasswordHistoryMapper extends BaseMapper<PasswordHistoryEntity> {

    @Select("""
            select id, account_id, password_hash, created_at
              from brainid_password_history
             where account_id = #{accountId}
             order by created_at desc, id desc
             limit #{limit}
            """)
    @Results(id = "passwordHistoryEntry", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "account_id", property = "accountId"),
            @Result(column = "password_hash", property = "passwordHash"),
            @Result(column = "created_at", property = "createdAt")
    })
    List<PasswordHistoryEntity> findRecent(@Param("accountId") long accountId, @Param("limit") int limit);

    @Delete("""
            delete from brainid_password_history
             where account_id = #{accountId}
               and id not in (
                   select id
                     from brainid_password_history
                    where account_id = #{accountId}
                    order by created_at desc, id desc
                    limit #{keep}
               )
            """)
    int trimToNewest(@Param("accountId") long accountId, @Param("keep") int keep);
}