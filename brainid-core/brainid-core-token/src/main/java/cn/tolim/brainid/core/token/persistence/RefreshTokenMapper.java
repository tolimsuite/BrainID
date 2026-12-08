package cn.tolim.brainid.core.token.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface RefreshTokenMapper extends BaseMapper<RefreshTokenEntity> {

    @Update("""
            update brainid_refresh_tokens
               set used_at = #{usedAt},
                   version = version + 1
             where id = #{id}
               and used_at is null
               and revoked_at is null
            """)
    int markUsed(@Param("id") long id, @Param("usedAt") Instant usedAt);

    @Update("""
            update brainid_refresh_tokens
               set revoked_at = #{revokedAt},
                   version = version + 1
             where family_id = #{familyId}
               and revoked_at is null
            """)
    int revokeFamily(@Param("familyId") String familyId, @Param("revokedAt") Instant revokedAt);

    @Update("""
            update brainid_refresh_tokens
               set revoked_at = #{revokedAt},
                   version = version + 1
             where subject_id = #{subjectId}
               and revoked_at is null
            """)
    int revokeSubject(@Param("subjectId") String subjectId, @Param("revokedAt") Instant revokedAt);
}