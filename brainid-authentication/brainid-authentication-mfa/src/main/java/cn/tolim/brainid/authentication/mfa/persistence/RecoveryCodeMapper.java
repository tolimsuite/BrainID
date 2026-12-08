package cn.tolim.brainid.authentication.mfa.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface RecoveryCodeMapper extends BaseMapper<RecoveryCodeEntity> {

    @Update("""
            update brainid_mfa_recovery_codes
               set used_at = #{usedAt},
                   version = version + 1
             where account_id = #{accountId}
               and code_hash = #{codeHash}
               and used_at is null
            """)
    int markUsed(
            @Param("accountId") long accountId,
            @Param("codeHash") String codeHash,
            @Param("usedAt") Instant usedAt);

    @Delete("delete from brainid_mfa_recovery_codes where account_id = #{accountId}")
    int deleteByAccountId(@Param("accountId") long accountId);
}