package cn.tolim.brainid.communal.data.passkey.service.impl;

import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import cn.tolim.brainid.communal.data.passkey.mapper.PasskeyChallengeMapper;
import cn.tolim.brainid.communal.data.passkey.service.PasskeyChallengeService;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Repository
@Transactional
public class PasskeyChallengeServiceImpl extends JpaServiceImpl<PasskeyChallengeMapper, PasskeyChallenge, String> implements PasskeyChallengeService {

    private static final Logger _logger = LoggerFactory.getLogger(PasskeyChallengeServiceImpl.class);

    @Override
    public PasskeyChallenge findByChallengeId(String challengeId) {
        _logger.debug("Finding challenge by ID: {}", challengeId);
        try {
            return getMapper().findByChallengeId(challengeId);
        } catch (Exception e) {
            _logger.error("Error finding challenge by ID: {}", challengeId, e);
            throw new RuntimeException("Failed to find challenge by ID: " + challengeId, e);
        }
    }

    @Override
    public PasskeyChallenge findLatestByUserIdAndType(String userId, String challengeType) {
        _logger.debug("Finding latest challenge for user: {} and type: {}", userId, challengeType);
        try {
            return getMapper().findLatestByUserIdAndType(userId, challengeType);
        } catch (Exception e) {
            _logger.error("Error finding latest challenge for user: {} and type: {}", userId, challengeType, e);
            throw new RuntimeException("Failed to find latest challenge for user and type", e);
        }
    }

    @Override
    public boolean saveChallenge(PasskeyChallenge challenge) {
        _logger.debug("Saving challenge for user: {} and type: {}", challenge.getUserId(), challenge.getChallengeType());
        try {

            // Only one active challenge per user and type may exist.
            deleteByUserIdAndType(challenge.getUserId(), challenge.getChallengeType());

            return insert(challenge);
        } catch (Exception e) {
            _logger.error("Error saving challenge for user: {}", challenge.getUserId(), e);
            throw new RuntimeException("Failed to save challenge", e);
        }
    }

    @Override
    public boolean deleteByChallengeId(String challengeId) {
        _logger.debug("Deleting challenge by ID: {}", challengeId);
        try {
            int result = getMapper().deleteByChallengeId(challengeId);
            return result > 0;
        } catch (Exception e) {
            _logger.error("Error deleting challenge by ID: {}", challengeId, e);
            throw new RuntimeException("Failed to delete challenge by ID: " + challengeId, e);
        }
    }

    @Override
    public int cleanExpiredChallenges() {
        _logger.debug("Cleaning expired challenges");
        try {
            int result = getMapper().cleanExpiredChallenges();
            _logger.info("Cleaned {} expired challenges", result);
            return result;
        } catch (Exception e) {
            _logger.error("Error cleaning expired challenges", e);
            throw new RuntimeException("Failed to clean expired challenges", e);
        }
    }

    @Override
    public int deleteByUserId(String userId) {
        _logger.debug("Deleting all challenges for user: {}", userId);
        try {
            int result = getMapper().deleteByUserId(userId);
            _logger.debug("Deleted {} challenges for user: {}", result, userId);
            return result;
        } catch (Exception e) {
            _logger.error("Error deleting challenges for user: {}", userId, e);
            throw new RuntimeException("Failed to delete challenges for user: " + userId, e);
        }
    }

    @Override
    public int deleteByUserIdAndType(String userId, String challengeType) {
        _logger.debug("Deleting challenges for user: {} and type: {}", userId, challengeType);
        try {
            int result = getMapper().deleteByUserIdAndType(userId, challengeType);
            _logger.debug("Deleted {} challenges for user: {} and type: {}", result, userId, challengeType);
            return result;
        } catch (Exception e) {
            _logger.error("Error deleting challenges for user: {} and type: {}", userId, challengeType, e);
            throw new RuntimeException("Failed to delete challenges for user and type", e);
        }
    }

    @Override
    public int countByUserId(String userId) {
        _logger.debug("Counting challenges for user: {}", userId);
        try {
            return getMapper().countByUserId(userId);
        } catch (Exception e) {
            _logger.error("Error counting challenges for user: {}", userId, e);
            throw new RuntimeException("Failed to count challenges for user: " + userId, e);
        }
    }

    @Override
    public boolean existsValidChallenge(String challengeId) {
        _logger.debug("Checking if valid challenge exists: {}", challengeId);
        try {
            return getMapper().existsValidChallenge(challengeId);
        } catch (Exception e) {
            _logger.error("Error checking valid challenge existence: {}", challengeId, e);
            throw new RuntimeException("Failed to check valid challenge existence", e);
        }
    }

    @Override
    @Transactional(noRollbackFor = ValidationException.class)
    public PasskeyChallenge validateAndConsumeChallenge(String challengeId, String expectedType) {
        _logger.debug("Validating and consuming challenge: {} with expected type: {}", challengeId, expectedType);
        try {
            PasskeyChallenge challenge = findByChallengeId(challengeId);

            if (challenge == null) {
                _logger.warn("Challenge not found: {}", challengeId);
                throw new NotFoundException(
                        "PASSKEY_CHALLENGE_NOT_FOUND",
                        "Passkey challenge not found: " + challengeId);
            }

            if (challenge.getExpiresDate().before(new Date())) {
                _logger.warn("Challenge expired: {}", challengeId);
                deleteByChallengeId(challengeId);
                throw new ValidationException(
                        "PASSKEY_CHALLENGE_EXPIRED",
                        "Passkey challenge expired: " + challengeId);
            }

            if (!expectedType.equals(challenge.getChallengeType())) {
                _logger.warn("Challenge type mismatch. Expected: {}, Actual: {}", expectedType, challenge.getChallengeType());
                throw new ValidationException(
                        "PASSKEY_CHALLENGE_TYPE_MISMATCH",
                        "Passkey challenge type mismatch for " + challengeId
                                + ": expected " + expectedType
                                + ", actual " + challenge.getChallengeType());
            }

            // Consume the challenge so a successful assertion cannot be replayed.
            deleteByChallengeId(challengeId);

            _logger.debug("Challenge validated and consumed successfully: {}", challengeId);
            return challenge;
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            _logger.error("Error validating and consuming challenge: {}", challengeId, e);
            throw new RuntimeException("Failed to validate and consume challenge", e);
        }
    }
}
