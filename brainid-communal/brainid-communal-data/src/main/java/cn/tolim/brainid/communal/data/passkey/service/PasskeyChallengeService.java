package cn.tolim.brainid.communal.data.passkey.service;

import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface PasskeyChallengeService extends IJpaService<PasskeyChallenge, String> {

    PasskeyChallenge findByChallengeId(String challengeId);

    PasskeyChallenge findLatestByUserIdAndType(String userId, String challengeType);

    boolean saveChallenge(PasskeyChallenge challenge);

    boolean deleteByChallengeId(String challengeId);

    int cleanExpiredChallenges();

    int deleteByUserId(String userId);

    int deleteByUserIdAndType(String userId, String challengeType);

    int countByUserId(String userId);

    boolean existsValidChallenge(String challengeId);

    PasskeyChallenge validateAndConsumeChallenge(String challengeId, String expectedType);
}
