package cn.tolim.brainid.core.lifecycle.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface AccountTokenMapper extends BaseMapper<AccountTokenEntity> {

    @Update("""
            update brainid_account_tokens
               set used_at = #{usedAt},
                   version = version + 1
             where id = #{id}
               and used_at is null
            """)
    int markUsed(@Param("id") long id, @Param("usedAt") Instant usedAt);

    @Delete("delete from brainid_account_tokens where expires_at < #{now} and used_at is null")
    int purgeExpired(@Param("now") Instant now);
}