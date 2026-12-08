package cn.tolim.brainid.core.lifecycle.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface InvitationMapper extends BaseMapper<InvitationEntity> {

    @Update("""
            update brainid_account_invitations
               set used_at = #{usedAt},
                   status = 'USED',
                   version = version + 1,
                   updated_at = #{usedAt}
             where id = #{id}
               and used_at is null
               and status = 'ACTIVE'
            """)
    int markUsed(@Param("id") long id, @Param("usedAt") Instant usedAt);

    @Delete("delete from brainid_account_invitations where expires_at < #{now} and used_at is null")
    int purgeExpired(@Param("now") Instant now);
}