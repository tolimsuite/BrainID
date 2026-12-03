package cn.tolim.brainid.communal.data.passkey.mapper;

import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import org.apache.ibatis.annotations.*;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface PasskeyChallengeMapper extends IJpaMapper<PasskeyChallenge, String> {

    @Select("SELECT * FROM brainid_passkey_challenges WHERE id = #{challengeId}")
    @Results({
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "challenge", property = "challenge"),
            @Result(column = "challenge_type", property = "challengeType"),
            @Result(column = "session_id", property = "sessionId"),
            @Result(column = "created_date", property = "createdDate"),
            @Result(column = "expires_date", property = "expiresDate"),
            @Result(column = "status", property = "status"),
            @Result(column = "inst_id", property = "instId")
    })
    PasskeyChallenge findByChallengeId(String challengeId);

    @Select("SELECT * FROM brainid_passkey_challenges WHERE user_id = #{userId} AND challenge_type = #{challengeType} ORDER BY created_date DESC LIMIT 1")
    @Results({
            @Result(column = "id", property = "id"),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "challenge", property = "challenge"),
            @Result(column = "challenge_type", property = "challengeType"),
            @Result(column = "session_id", property = "sessionId"),
            @Result(column = "created_date", property = "createdDate"),
            @Result(column = "expires_date", property = "expiresDate"),
            @Result(column = "status", property = "status"),
            @Result(column = "inst_id", property = "instId")
    })
    PasskeyChallenge findLatestByUserIdAndType(@Param("userId") String userId, @Param("challengeType") String challengeType);

    @Delete("DELETE FROM brainid_passkey_challenges WHERE id = #{challengeId}")
    int deleteByChallengeId(String challengeId);

    @Delete("DELETE FROM brainid_passkey_challenges WHERE expires_date < NOW()")
    int cleanExpiredChallenges();

    @Delete("DELETE FROM brainid_passkey_challenges WHERE user_id = #{userId}")
    int deleteByUserId(String userId);

    @Delete("DELETE FROM brainid_passkey_challenges WHERE user_id = #{userId} AND challenge_type = #{challengeType}")
    int deleteByUserIdAndType(@Param("userId") String userId, @Param("challengeType") String challengeType);

    @Select("SELECT COUNT(*) FROM brainid_passkey_challenges WHERE user_id = #{userId}")
    int countByUserId(String userId);

    @Select("SELECT COUNT(*) > 0 FROM brainid_passkey_challenges WHERE id = #{challengeId} AND expires_date > NOW()")
    boolean existsValidChallenge(String challengeId);
}
