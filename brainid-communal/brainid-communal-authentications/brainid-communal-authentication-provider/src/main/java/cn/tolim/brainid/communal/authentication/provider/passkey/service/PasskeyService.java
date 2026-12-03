package cn.tolim.brainid.communal.authentication.provider.passkey.service;

import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;

import java.util.List;
import java.util.Map;

public interface PasskeyService {

    Map<String, Object> generateRegistrationOptions(String userId, String username, String displayName);

    UserPasskey verifyRegistrationResponse(String userId, Map<String, Object> registrationResponse);

    Map<String, Object> generateAuthenticationOptions(String userId);

    Map<String, Object> verifyAuthenticationResponse(Map<String, Object> authenticationResponse);

    List<UserPasskey> getUserPasskeys(String userId);

    boolean deletePasskey(String userId, String credentialId);

    boolean savePasskey(UserPasskey userPasskey);

    UserPasskey getPasskeyByCredentialId(String credentialId);

    boolean updateSignatureCount(String credentialId, Long signatureCount);

    boolean saveChallenge(PasskeyChallenge challenge);

    PasskeyChallenge getChallenge(String challengeId);

    int cleanExpiredChallenges();

    boolean hasAnyRegisteredPasskeys();
}
