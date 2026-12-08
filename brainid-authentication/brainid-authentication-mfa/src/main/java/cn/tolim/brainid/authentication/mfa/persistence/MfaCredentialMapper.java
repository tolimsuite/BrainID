package cn.tolim.brainid.authentication.mfa.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface MfaCredentialMapper extends BaseMapper<MfaCredentialEntity> {

    @Update("""
            update brainid_mfa_credentials
               set last_used_at = #{usedAt},
                   updated_at = #{usedAt},
                   version = version + 1
             where id = #{credentialId}
               and account_id = #{accountId}
               and disabled = false
               and deleted = false
            """)
    int markUsed(
            @Param("accountId") long accountId,
            @Param("credentialId") long credentialId,
            @Param("usedAt") Instant usedAt);

    @Update("""
            update brainid_mfa_credentials
               set disabled = true,
                   updated_at = #{updatedAt},
                   version = version + 1
             where id = #{credentialId}
               and account_id = #{accountId}
               and disabled = false
               and deleted = false
            """)
    int disable(
            @Param("accountId") long accountId,
            @Param("credentialId") long credentialId,
            @Param("updatedAt") Instant updatedAt);

    @Update("""
            update brainid_mfa_credentials
               set sign_count = #{newSignCount},
                   last_used_at = #{usedAt},
                   updated_at = #{usedAt},
                   version = version + 1
             where id = #{credentialId}
               and account_id = #{accountId}
               and factor_type = 'webauthn'
               and disabled = false
               and deleted = false
               and sign_count = #{expectedSignCount}
            """)
    int advanceSignatureCounter(
            @Param("accountId") long accountId,
            @Param("credentialId") long credentialId,
            @Param("expectedSignCount") long expectedSignCount,
            @Param("newSignCount") long newSignCount,
            @Param("usedAt") Instant usedAt);
}