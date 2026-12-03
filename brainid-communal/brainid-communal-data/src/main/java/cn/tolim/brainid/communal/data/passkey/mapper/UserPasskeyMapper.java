package cn.tolim.brainid.communal.data.passkey.mapper;

import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import org.apache.ibatis.annotations.*;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface UserPasskeyMapper extends IJpaMapper<UserPasskey, String> {

    @Select("SELECT * FROM brainid_user_passkeys WHERE user_id = #{userId} AND status = 1 ORDER BY created_date DESC")
    @Results({
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "credential_id", property = "credentialId"),
            @Result(column = "public_key", property = "publicKey"),
            @Result(column = "signature_count", property = "signatureCount"),
            @Result(column = "aaguid", property = "aaguid"),
            @Result(column = "display_name", property = "displayName"),
            @Result(column = "device_type", property = "deviceType"),
            @Result(column = "created_date", property = "createdDate"),
            @Result(column = "last_used_date", property = "lastUsedDate"),
            @Result(column = "status", property = "status"),
            @Result(column = "inst_id", property = "instId")
    })
    List<UserPasskey> findByUserId(String userId);

    @Select("SELECT * FROM brainid_user_passkeys WHERE credential_id = #{credentialId} AND status = 1")
    @Results({
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "credential_id", property = "credentialId"),
            @Result(column = "public_key", property = "publicKey"),
            @Result(column = "signature_count", property = "signatureCount"),
            @Result(column = "aaguid", property = "aaguid"),
            @Result(column = "display_name", property = "displayName"),
            @Result(column = "device_type", property = "deviceType"),
            @Result(column = "created_date", property = "createdDate"),
            @Result(column = "last_used_date", property = "lastUsedDate"),
            @Result(column = "status", property = "status"),
            @Result(column = "inst_id", property = "instId")
    })
    UserPasskey findByCredentialId(String credentialId);

    @Select("SELECT * FROM brainid_user_passkeys WHERE user_id = #{userId} AND credential_id = #{credentialId} AND status = 1")
    @Results({
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "credential_id", property = "credentialId"),
            @Result(column = "public_key", property = "publicKey"),
            @Result(column = "signature_count", property = "signatureCount"),
            @Result(column = "aaguid", property = "aaguid"),
            @Result(column = "display_name", property = "displayName"),
            @Result(column = "device_type", property = "deviceType"),
            @Result(column = "created_date", property = "createdDate"),
            @Result(column = "last_used_date", property = "lastUsedDate"),
            @Result(column = "status", property = "status"),
            @Result(column = "inst_id", property = "instId")
    })
    UserPasskey findByUserIdAndCredentialId(@Param("userId") String userId, @Param("credentialId") String credentialId);

    @Update("UPDATE brainid_user_passkeys SET signature_count = #{signatureCount}, last_used_date = NOW() WHERE credential_id = #{credentialId}")
    int updateSignatureCount(@Param("credentialId") String credentialId, @Param("signatureCount") Long signatureCount);

    @Delete("DELETE FROM brainid_user_passkeys WHERE user_id = #{userId} AND credential_id = #{credentialId}")
    int deleteByUserIdAndCredentialId(@Param("userId") String userId, @Param("credentialId") String credentialId);

    @Delete("DELETE FROM brainid_user_passkeys WHERE status = 0 AND created_date < NOW() - INTERVAL '30 days'")
    int cleanExpiredPasskeys();

    @Select("SELECT COUNT(*) FROM brainid_user_passkeys WHERE user_id = #{userId} AND status = 1")
    int countByUserId(String userId);

    @Select("SELECT COUNT(*) > 0 FROM brainid_user_passkeys WHERE credential_id = #{credentialId} AND status = 1")
    boolean existsByCredentialId(String credentialId);
}
