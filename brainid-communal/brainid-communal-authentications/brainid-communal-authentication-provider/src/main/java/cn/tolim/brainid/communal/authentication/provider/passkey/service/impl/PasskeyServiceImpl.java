package cn.tolim.brainid.communal.authentication.provider.passkey.service.impl;

import cn.tolim.brainid.communal.authentication.provider.passkey.config.PasskeyProperties;
import cn.tolim.brainid.communal.authentication.provider.passkey.service.PasskeyService;
import cn.tolim.brainid.communal.authentication.provider.passkey.util.PasskeyUtils;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import cn.tolim.brainid.communal.data.passkey.service.PasskeyChallengeService;
import cn.tolim.brainid.communal.data.passkey.service.UserPasskeyService;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.*;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.COSEKey;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.verifier.exception.VerificationException;
import org.apache.commons.codec.binary.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.*;

@Service
public class PasskeyServiceImpl implements PasskeyService {
    private static final Logger _logger = LoggerFactory.getLogger(PasskeyServiceImpl.class);

    private static final String CHALLENGE_TYPE_REGISTRATION = "REGISTRATION";
    private static final String CHALLENGE_TYPE_AUTHENTICATION = "AUTHENTICATION";
    private static final String CREDENTIAL_TYPE_PUBLIC_KEY = "public-key";
    private static final String DEFAULT_INST_ID = "1";
    private static final String DEFAULT_DEVICE_NAME = "Passkey 设备";
    private final SecureRandom secureRandom = new SecureRandom();
    private final IdGeneratorFactory idGeneratorFactory = new IdGeneratorFactory();
    @Autowired
    private WebAuthnManager webAuthnManager;
    @Autowired
    private ObjectConverter objectConverter;
    @Autowired
    private PasskeyProperties passkeyProperties;
    @Autowired
    private List<PublicKeyCredentialParameters> publicKeyCredentialParameters;
    @Autowired
    private UserPasskeyService userPasskeyService;
    @Autowired
    private PasskeyChallengeService passkeyChallengeService;

    @Override
    public Map<String, Object> generateRegistrationOptions(String userId, String username, String displayName) {
        _logger.debug("Generating registration options for user: {}", userId);

        try {
            String challengeId = generateAndSaveChallenge(userId, CHALLENGE_TYPE_REGISTRATION);
            String challengeBase64 = getChallenge(challengeId).getChallenge();

            Map<String, Object> options = buildRegistrationOptions(userId, username, displayName, challengeId, challengeBase64);

            _logger.debug("Registration options generated successfully for user: {}", userId);
            return options;

        } catch (Exception e) {
            _logger.error("Error generating registration options for user: {}", userId, e);
            throw new IllegalStateException(
                    "Unable to generate Passkey registration options for user " + userId, e);
        }
    }

    private String generateAndSaveChallenge(String userId, String challengeType) {
        PasskeyChallenge passkeyChallenge = PasskeyUtils.generateChallenge(
                userId, challengeType, passkeyProperties.getChallenge().getLength());
        passkeyChallenge.setInstId(DEFAULT_INST_ID);
        passkeyChallengeService.saveChallenge(passkeyChallenge);

        return passkeyChallenge.getId();
    }

    private Map<String, Object> buildRegistrationOptions(String userId, String username, String displayName,
                                                         String challengeId, String challengeBase64) {
        Map<String, Object> options = new HashMap<>();
        options.put("challenge", challengeBase64);
        options.put("challengeId", challengeId);
        options.put("timeout", passkeyProperties.getChallenge().getTimeoutMs());
        options.put("attestation", passkeyProperties.getAuthenticator().getAttestation());

        options.put("rp", buildRelyingPartyInfo());

        options.put("user", buildUserInfo(userId, username, displayName));

        options.put("pubKeyCredParams", buildPublicKeyCredentialParams());

        options.put("authenticatorSelection", buildAuthenticatorSelection());

        List<Map<String, Object>> excludeCredentials = buildExcludeCredentials(userId);
        if (!excludeCredentials.isEmpty()) {
            options.put("excludeCredentials", excludeCredentials);
        }

        return options;
    }

    private Map<String, Object> buildRelyingPartyInfo() {
        return PasskeyUtils.buildRelyingPartyInfo(passkeyProperties.getRelyingParty());
    }

    private Map<String, Object> buildUserInfo(String userId, String username, String displayName) {
        return PasskeyUtils.buildUserInfo(userId, username, displayName);
    }

    private List<Map<String, Object>> buildPublicKeyCredentialParams() {
        return PasskeyUtils.buildPublicKeyCredentialParams(publicKeyCredentialParameters);
    }

    private Map<String, Object> buildAuthenticatorSelection() {
        return PasskeyUtils.buildAuthenticatorSelection(passkeyProperties.getAuthenticator());
    }

    private List<Map<String, Object>> buildExcludeCredentials(String userId) {
        List<UserPasskey> existingPasskeys = userPasskeyService.findByUserId(userId);
        return PasskeyUtils.buildCredentialList(existingPasskeys);
    }

    @Override
    public UserPasskey verifyRegistrationResponse(String userId, Map<String, Object> registrationResponse) {
        _logger.debug("Verifying registration response for user: {}", userId);

        try {
            PasskeyChallenge challenge = validateChallenge(registrationResponse, CHALLENGE_TYPE_REGISTRATION);
            if (challenge == null) {
                _logger.warn("Invalid or expired registration challenge for user: {}", userId);
                return null;
            }

            RegistrationResponseData responseData = parseRegistrationResponse(registrationResponse);

            ServerProperty serverProperty = createServerProperty(responseData.clientDataJSON, challenge.getChallenge());

            RegistrationData registrationData = performRegistrationVerification(responseData, serverProperty);

            UserPasskey userPasskey = createUserPasskey(userId, responseData.credentialIdBase64, registrationData);
            boolean saved = savePasskey(userPasskey);

            challenge.setStatus(1);
            passkeyChallengeService.saveChallenge(challenge);

            _logger.debug("Registration verification completed for user: {}, result: {}", userId, saved);
            return saved ? userPasskey : null;

        } catch (VerificationException e) {
            _logger.error("WebAuthn validation failed for user: {}", userId, e);
            throw new IllegalStateException(
                    "WebAuthn registration verification failed for user " + userId, e);
        } catch (Exception e) {
            _logger.error("Error verifying registration response for user: {}", userId, e);
            throw new IllegalStateException(
                    "Unable to verify Passkey registration response for user " + userId, e);
        }
    }

    private PasskeyChallenge validateChallenge(Map<String, Object> response, String expectedType) {
        String challengeId = (String) response.get("challengeId");
        _logger.debug("Validating challenge with ID: {} and expected type: {}", challengeId, expectedType);

        PasskeyChallenge challenge = passkeyChallengeService.findByChallengeId(challengeId);

        if (challenge == null) {
            _logger.warn("Challenge not found for ID: {}", challengeId);
            return null;
        }

        _logger.debug("Challenge expired: {}, Challenge type: {}, Expected type: {}, Status: {}",
                challenge.isExpired(), challenge.getChallengeType(), expectedType, challenge.getStatus());

        if (challenge.isExpired()) {
            _logger.warn("Challenge expired for ID: {}", challengeId);
            return null;
        }

        if (!expectedType.equals(challenge.getChallengeType())) {
            _logger.warn("Challenge type mismatch for ID: {}. Expected: {}, Actual: {}",
                    challengeId, expectedType, challenge.getChallengeType());
            return null;
        }

        if (challenge.getStatus() != null && challenge.getStatus() != 0) {
            _logger.warn("Challenge already used or expired for ID: {}. Status: {}", challengeId, challenge.getStatus());
            return null;
        }

        _logger.debug("Challenge validation successful for ID: {}", challengeId);
        return challenge;
    }

    private RegistrationResponseData parseRegistrationResponse(Map<String, Object> registrationResponse) {
        String credentialIdBase64 = (String) registrationResponse.get("credentialId");
        String attestationObjectBase64 = (String) registrationResponse.get("attestationObject");
        String clientDataJSONBase64 = (String) registrationResponse.get("clientDataJSON");

        if (credentialIdBase64 == null || attestationObjectBase64 == null || clientDataJSONBase64 == null) {
            throw new IllegalArgumentException(
                    "Passkey registration response is missing credential data");
        }

        RegistrationResponseData data = new RegistrationResponseData();
        data.credentialIdBase64 = credentialIdBase64;
        data.attestationObjectBase64 = attestationObjectBase64;
        data.clientDataJSONBase64 = clientDataJSONBase64;
        data.clientDataJSON = Base64.decodeBase64(clientDataJSONBase64);

        return data;
    }

    private ServerProperty createServerProperty(byte[] clientDataJSON, String challengeBase64) {
        return PasskeyUtils.createServerProperty(
                clientDataJSON, challengeBase64, passkeyProperties.getRelyingParty(), objectConverter);
    }

    private RegistrationData performRegistrationVerification(RegistrationResponseData responseData, ServerProperty serverProperty) {
        try {
            RegistrationParameters registrationParameters = new RegistrationParameters(
                    serverProperty,
                    publicKeyCredentialParameters,
                    false,
                    true
            );

            String registrationResponseJSON = objectConverter.getJsonConverter().writeValueAsString(
                    Map.of(
                            "id", responseData.credentialIdBase64,
                            "rawId", responseData.credentialIdBase64,
                            "response", Map.of(
                                    "attestationObject", responseData.attestationObjectBase64,
                                    "clientDataJSON", responseData.clientDataJSONBase64
                            ),
                            "type", CREDENTIAL_TYPE_PUBLIC_KEY
                    )
            );

            RegistrationData registrationData = webAuthnManager.parseRegistrationResponseJSON(registrationResponseJSON);
            webAuthnManager.verify(registrationData, registrationParameters);

            return registrationData;

        } catch (Exception e) {
            _logger.error("Registration verification failed: {}", e.getMessage(), e);
            throw new IllegalStateException("Passkey registration verification failed", e);
        }
    }

    private UserPasskey createUserPasskey(String userId, String credentialIdBase64, RegistrationData registrationData) {
        UserPasskey userPasskey = new UserPasskey();
        userPasskey.setId(idGeneratorFactory.generate());
        userPasskey.setUserId(userId);
        userPasskey.setCredentialId(credentialIdBase64);

        AttestedCredentialData attestedCredentialData = registrationData.getAttestationObject()
                .getAuthenticatorData().getAttestedCredentialData();
        if (attestedCredentialData != null) {
            try {
                userPasskey.setPublicKey(Base64.encodeBase64String(
                        objectConverter.getCborConverter().writeValueAsBytes(attestedCredentialData.getCOSEKey())
                ));
            } catch (Exception e) {
                _logger.error("Failed to encode public key: {}", e.getMessage(), e);
                throw new IllegalStateException("Unable to encode Passkey public key", e);
            }
        }

        userPasskey.setDisplayName(DEFAULT_DEVICE_NAME);
        userPasskey.setDeviceType(passkeyProperties.getAuthenticator().getAttachment());
        userPasskey.setInstId(DEFAULT_INST_ID);
        userPasskey.setCreatedDate(new Date());
        userPasskey.setLastUsedDate(new Date());
        userPasskey.setSignatureCount(registrationData.getAttestationObject()
                .getAuthenticatorData().getSignCount());

        return userPasskey;
    }

    @Override
    public Map<String, Object> generateAuthenticationOptions(String userId) {
        _logger.debug("Generating authentication options for usernameless authentication");

        try {
            byte[] challenge = new byte[passkeyProperties.getChallenge().getLength()];
            secureRandom.nextBytes(challenge);
            String challengeBase64 = Base64.encodeBase64URLSafeString(challenge);

            String challengeId = new IdGeneratorFactory().generate();
            PasskeyChallenge passkeyChallenge = new PasskeyChallenge(challengeId, challengeBase64, "AUTHENTICATION");
            passkeyChallenge.setUserId(null);
            passkeyChallenge.setInstId("1");
            passkeyChallengeService.saveChallenge(passkeyChallenge);

            Map<String, Object> options = new HashMap<>();
            options.put("challenge", challengeBase64);
            options.put("challengeId", challengeId);
            options.put("timeout", passkeyProperties.getChallenge().getTimeoutMs());
            options.put("rpId", passkeyProperties.getRelyingParty().getId());
            options.put("userVerification", passkeyProperties.getAuthenticator().getUserVerification());

            // Omit allowCredentials for username-less login so the authenticator can choose a credential.
            _logger.debug("Generated options for usernameless authentication");

            return options;

        } catch (Exception e) {
            _logger.error("Error generating authentication options for usernameless authentication", e);
            throw new IllegalStateException("Unable to generate Passkey authentication options", e);
        }
    }

    @Override
    public Map<String, Object> verifyAuthenticationResponse(Map<String, Object> authenticationResponse) {
        _logger.debug("Verifying authentication response");

        try {
            PasskeyChallenge challenge = validateChallenge(authenticationResponse, CHALLENGE_TYPE_AUTHENTICATION);
            if (challenge == null) {
                _logger.warn("Invalid or expired authentication challenge");
                return null;
            }

            AuthenticationResponseData responseData = parseAuthenticationResponse(authenticationResponse);

            UserPasskey passkey = userPasskeyService.findByCredentialId(responseData.credentialIdBase64);
            if (passkey == null) {
                _logger.warn("Passkey not found for the supplied credential");
                return null;
            }

            if (!validateChallengeUserMatch(challenge, passkey)) {
                return null;
            }

            ServerProperty serverProperty = createServerProperty(responseData.clientDataJSON, challenge.getChallenge());

            Map<String, Object> result = performAuthenticationVerification(responseData, passkey, serverProperty);

            challenge.setStatus(1);
            passkeyChallengeService.validateAndConsumeChallenge(challenge.getId(), challenge.getChallengeType());

            _logger.debug("Authentication verification completed successfully");
            return result;

        } catch (VerificationException e) {
            _logger.error("WebAuthn validation failed", e);
            throw new IllegalStateException("WebAuthn authentication verification failed", e);
        } catch (Exception e) {
            _logger.error("Error verifying authentication response", e);
            throw new IllegalStateException("Unable to verify Passkey authentication response", e);
        }
    }

    private AuthenticationResponseData parseAuthenticationResponse(Map<String, Object> authenticationResponse) {
        String credentialIdBase64 = (String) authenticationResponse.get("credentialId");
        String authenticatorDataBase64 = (String) authenticationResponse.get("authenticatorData");
        String clientDataJSONBase64 = (String) authenticationResponse.get("clientDataJSON");
        String signatureBase64 = (String) authenticationResponse.get("signature");
        String userHandleBase64 = (String) authenticationResponse.get("userHandle");

        if (credentialIdBase64 == null || authenticatorDataBase64 == null ||
                clientDataJSONBase64 == null || signatureBase64 == null) {
            throw new IllegalArgumentException(
                    "Passkey authentication response is missing credential data");
        }

        AuthenticationResponseData data = new AuthenticationResponseData();
        data.credentialIdBase64 = credentialIdBase64;
        data.authenticatorDataBase64 = authenticatorDataBase64;
        data.clientDataJSONBase64 = clientDataJSONBase64;
        data.signatureBase64 = signatureBase64;
        data.userHandleBase64 = userHandleBase64;
        data.clientDataJSON = Base64.decodeBase64(clientDataJSONBase64);

        return data;
    }

    private boolean validateChallengeUserMatch(PasskeyChallenge challenge, UserPasskey passkey) {
        if (challenge.getUserId() != null && !challenge.getUserId().equals(passkey.getUserId())) {
            _logger.warn("Challenge user mismatch: expected {}, found {}", challenge.getUserId(), passkey.getUserId());
            return false;
        }
        return true;
    }

    private Map<String, Object> performAuthenticationVerification(AuthenticationResponseData responseData,
                                                                  UserPasskey passkey, ServerProperty serverProperty) {
        try {
            byte[] credentialId = Base64.decodeBase64(responseData.credentialIdBase64);
            byte[] authenticatorData = Base64.decodeBase64(responseData.authenticatorDataBase64);
            byte[] signature = Base64.decodeBase64(responseData.signatureBase64);
            byte[] userHandle = responseData.userHandleBase64 != null ? Base64.decodeBase64(responseData.userHandleBase64) : null;

            CredentialRecord credentialRecord = buildCredentialRecord(passkey, credentialId);

            AuthenticationParameters authenticationParameters = new AuthenticationParameters(
                    serverProperty,
                    credentialRecord,
                    false,
                    true
            );

            authenticationParameters = new AuthenticationParameters(
                    serverProperty,
                    credentialRecord,
                    Arrays.asList(credentialId),
                    false,
                    true
            );

            String authenticationResponseJSON = objectConverter.getJsonConverter().writeValueAsString(
                    Map.of(
                            "id", responseData.credentialIdBase64,
                            "rawId", responseData.credentialIdBase64,
                            "response", Map.of(
                                    "authenticatorData", responseData.authenticatorDataBase64,
                                    "clientDataJSON", responseData.clientDataJSONBase64,
                                    "signature", responseData.signatureBase64,
                                    "userHandle", responseData.userHandleBase64 != null ? responseData.userHandleBase64 : ""
                            ),
                            "type", CREDENTIAL_TYPE_PUBLIC_KEY
                    )
            );

            AuthenticationData authenticationData = webAuthnManager.parseAuthenticationResponseJSON(authenticationResponseJSON);
            webAuthnManager.verify(authenticationData, authenticationParameters);

            passkey.setLastUsedDate(new Date());
            passkey.setSignatureCount(authenticationData.getAuthenticatorData().getSignCount());
            userPasskeyService.saveOrUpdatePasskey(passkey);

            return Map.of(
                    "success", true,
                    "userId", passkey.getUserId(),
                    "credentialId", passkey.getCredentialId(),
                    "displayName", passkey.getDisplayName() != null ? passkey.getDisplayName() : "Unknown Device"
            );

        } catch (Exception e) {
            _logger.error("Authentication verification failed: {}", e.getMessage(), e);
            throw new IllegalStateException("Passkey authentication verification failed", e);
        }
    }

    private CredentialRecord buildCredentialRecord(UserPasskey passkey, byte[] credentialId) {
        try {
            byte[] publicKeyBytes = Base64.decodeBase64(passkey.getPublicKey());
            COSEKey coseKey = objectConverter.getCborConverter().readValue(publicKeyBytes, COSEKey.class);

            AttestedCredentialData attestedCredentialData = new AttestedCredentialData(
                    passkey.getAaguid() != null ? new AAGUID(Base64.decodeBase64(passkey.getAaguid())) : AAGUID.NULL,
                    credentialId,
                    coseKey
            );

            return new CredentialRecordImpl(
                    null,
                    false,
                    false,
                    false,
                    passkey.getSignatureCount(),
                    attestedCredentialData,
                    null,
                    null,
                    null,
                    null
            );

        } catch (Exception e) {
            _logger.error("Failed to build CredentialRecord: {}", e.getMessage(), e);
            throw new IllegalStateException("Unable to build Passkey credential record", e);
        }
    }

    @Override
    public List<UserPasskey> getUserPasskeys(String userId) {
        return userPasskeyService.findByUserId(userId);
    }

    @Override
    public boolean deletePasskey(String userId, String credentialId) {
        UserPasskey passkey = userPasskeyService.findByCredentialId(credentialId);
        if (passkey != null && userId.equals(passkey.getUserId())) {
            return userPasskeyService.deletePasskey(userId, credentialId);
        }
        return false;
    }

    @Override
    public boolean hasAnyRegisteredPasskeys() {
        try {
            // Query only active Passkeys to avoid loading revoked credentials.
            List<UserPasskey> allPasskeys = userPasskeyService.findAll();
            if (allPasskeys == null || allPasskeys.isEmpty()) {
                return false;
            }

            for (UserPasskey passkey : allPasskeys) {
                if (passkey.getStatus() != null && passkey.getStatus() == 1) {
                    return true;
                }
            }

            return false;
        } catch (Exception e) {
            _logger.error("Error checking for any registered passkeys", e);
            return false;
        }
    }

    @Override
    public boolean savePasskey(UserPasskey userPasskey) {
        try {
            if (userPasskey == null || userPasskey.getId() == null) {
                _logger.warn("Cannot save null passkey or passkey with null ID");
                return false;
            }

            _logger.debug("Saving passkey: ID={}, userId={}, credentialId={}",
                    userPasskey.getId(), userPasskey.getUserId(), userPasskey.getCredentialId());

            userPasskeyService.saveOrUpdatePasskey(userPasskey);

            _logger.debug("Passkey saved successfully");
            return true;

        } catch (Exception e) {
            _logger.error("Error saving passkey: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public UserPasskey getPasskeyByCredentialId(String credentialId) {
        _logger.debug("Looking for passkey with credentialId: {}", credentialId);

        UserPasskey result = userPasskeyService.findByCredentialId(credentialId);

        if (result != null) {
            _logger.debug("Found passkey for user: {}", result.getUserId());
            return result;
        }

        _logger.debug("No passkey found for credentialId: {}", credentialId);
        return null;
    }

    @Override
    public boolean updateSignatureCount(String credentialId, Long signatureCount) {
        UserPasskey passkey = userPasskeyService.findByCredentialId(credentialId);
        if (passkey != null) {
            passkey.setSignatureCount(signatureCount);
            userPasskeyService.saveOrUpdatePasskey(passkey);
            return true;
        }
        return false;
    }

    @Override
    public boolean saveChallenge(PasskeyChallenge challenge) {
        try {
            passkeyChallengeService.saveChallenge(challenge);
            return true;
        } catch (Exception e) {
            _logger.error("Error saving challenge", e);
            return false;
        }
    }

    @Override
    public PasskeyChallenge getChallenge(String challengeId) {
        return passkeyChallengeService.findByChallengeId(challengeId);
    }

    @Override
    public int cleanExpiredChallenges() {
        return passkeyChallengeService.cleanExpiredChallenges();
    }

    private static class RegistrationResponseData {
        String credentialIdBase64;
        String attestationObjectBase64;
        String clientDataJSONBase64;
        byte[] clientDataJSON;
    }

    private static class AuthenticationResponseData {
        String credentialIdBase64;
        String authenticatorDataBase64;
        String clientDataJSONBase64;
        String signatureBase64;
        String userHandleBase64;
        byte[] clientDataJSON;
    }
}
