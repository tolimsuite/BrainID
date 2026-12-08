package cn.tolim.brainid.core.token.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface PersonalAccessTokenMapper extends BaseMapper<PersonalAccessTokenEntity> {

    @Update("""
            update brainid_personal_access_tokens
               set revoked_at = #{revokedAt},
                   version = version + 1
             where id = #{id}
               and account_id = #{accountId}
               and revoked_at is null
            """)
    int revoke(
            @Param("accountId") long accountId,
            @Param("id") long id,
            @Param("revokedAt") Instant revokedAt);

    @Update("""
            update brainid_personal_access_tokens
               set last_used_at = #{usedAt},
                   version = version + 1
             where id = #{id}
            """)
    int touchLastUsed(@Param("id") long id, @Param("usedAt") Instant usedAt);
}