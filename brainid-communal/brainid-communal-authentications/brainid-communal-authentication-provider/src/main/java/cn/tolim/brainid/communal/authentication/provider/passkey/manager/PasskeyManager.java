package cn.tolim.brainid.communal.authentication.provider.passkey.manager;

import cn.tolim.brainid.communal.authentication.provider.passkey.service.PasskeyService;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class PasskeyManager {
    private static final Logger _logger = LoggerFactory.getLogger(PasskeyManager.class);

    @Autowired
    private PasskeyService passkeyService;

    public Map<String, Object> beginRegistration(String userId, String username, String displayName) {
        _logger.debug("Beginning Passkey registration for user: {}", userId);

        try {
            List<UserPasskey> existingPasskeys = passkeyService.getUserPasskeys(userId);
            // Limit each user to five Passkeys.
            if (existingPasskeys.size() >= 5) {
                _logger.warn("User {} already has maximum number of Passkeys", userId);
                throw new RuntimeException("用户已达到Passkey数量上限");
            }

            return passkeyService.generateRegistrationOptions(userId, username, displayName);

        } catch (Exception e) {
            _logger.error("Error beginning registration for user: {}", userId, e);
            throw new RuntimeException("开始注册失败: " + e.getMessage(), e);
        }
    }

    public UserPasskey finishRegistration(String userId, Map<String, Object> registrationResponse) {
        _logger.debug("Finishing Passkey registration for user: {}", userId);

        try {
            UserPasskey newPasskey = passkeyService.verifyRegistrationResponse(userId, registrationResponse);

            if (newPasskey != null) {
                _logger.info("Passkey registration completed successfully for user: {}", userId);
            } else {
                _logger.warn("Passkey registration failed for user: {}", userId);
            }

            return newPasskey;

        } catch (Exception e) {
            _logger.error("Error finishing registration for user: {}", userId, e);
            throw new IllegalStateException("Unable to finish Passkey registration for user " + userId, e);
        }
    }

    public Map<String, Object> beginAuthentication(String userId) {
        _logger.debug("Beginning Passkey authentication for user: {}", userId);

        try {
            if (userId != null && !userId.isEmpty()) {
                List<UserPasskey> userPasskeys = passkeyService.getUserPasskeys(userId);
                if (userPasskeys.isEmpty()) {
                    _logger.warn("No active Passkeys found for user: {}", userId);
                    throw new RuntimeException("用户没有可用的Passkey");
                }
            }

            return passkeyService.generateAuthenticationOptions(userId);

        } catch (Exception e) {
            _logger.error("Error beginning authentication for user: {}", userId, e);
            throw new RuntimeException("开始认证失败: " + e.getMessage(), e);
        }
    }

    public Map<String, Object> finishAuthentication(Map<String, Object> authenticationResponse) {
        _logger.debug("Finishing Passkey authentication");

        try {
            Map<String, Object> result = passkeyService.verifyAuthenticationResponse(authenticationResponse);

            if (result != null && Boolean.TRUE.equals(result.get("success"))) {
                String userId = (String) result.get("userId");
                _logger.info("Passkey authentication completed successfully for user: {}", userId);
            } else {
                _logger.warn("Passkey authentication failed");
            }

            return result;

        } catch (Exception e) {
            _logger.error("Error finishing authentication", e);
            throw new IllegalStateException("Unable to finish Passkey authentication", e);
        }
    }

    public List<UserPasskey> getUserPasskeys(String userId) {
        _logger.debug("Getting Passkeys for user: {}", userId);
        return passkeyService.getUserPasskeys(userId);
    }

    public boolean deleteUserPasskey(String userId, String credentialId) {
        _logger.debug("Deleting Passkey for user: {}, credentialId: {}", userId, credentialId);

        try {
            boolean success = passkeyService.deletePasskey(userId, credentialId);

            if (success) {
                _logger.info("Passkey deleted successfully for user: {}", userId);
            } else {
                _logger.warn("Failed to delete Passkey for user: {}", userId);
            }

            return success;

        } catch (Exception e) {
            _logger.error("Error deleting Passkey for user: {}", userId, e);
            return false;
        }
    }

    public boolean isPasskeySupported(String userId) {
        return true;
    }

    public Map<String, Object> getPasskeyStats(String userId) {
        List<UserPasskey> passkeys = passkeyService.getUserPasskeys(userId);

        Map<String, Object> stats = new java.util.HashMap<>();
        stats.put("totalCount", passkeys.size());
        stats.put("maxAllowed", 5);
        stats.put("canAddMore", passkeys.size() < 5);

        return stats;
    }

    public int cleanExpiredChallenges() {
        _logger.debug("Cleaning expired challenges");
        return passkeyService.cleanExpiredChallenges();
    }

    public boolean hasAnyRegisteredPasskeys() {
        try {
            return passkeyService.hasAnyRegisteredPasskeys();
        } catch (Exception e) {
            _logger.error("Error checking for any registered passkeys", e);
            return false;
        }
    }
}
