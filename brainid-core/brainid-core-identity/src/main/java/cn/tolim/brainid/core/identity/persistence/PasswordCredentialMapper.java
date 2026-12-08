package cn.tolim.brainid.core.identity.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface PasswordCredentialMapper extends BaseMapper<PasswordCredentialEntity> {

    @Insert("""
            insert into brainid_account_credentials
                (id, account_id, credential_type, secret_hash, version, created_at, updated_at)
            values
                (#{id}, #{accountId}, 'password', #{secretHash}, 0, #{now}, #{now})
            on conflict (account_id, credential_type)
            do update set
                secret_hash = excluded.secret_hash,
                updated_at = excluded.updated_at,
                version = brainid_account_credentials.version + 1
            """)
    int upsertPasswordCredential(
            @Param("id") long id,
            @Param("accountId") long accountId,
            @Param("secretHash") String secretHash,
            @Param("now") Instant now);
}