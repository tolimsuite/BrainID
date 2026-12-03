package cn.tolim.brainid.communal.authentication.provider.passkey.util;

import cn.tolim.brainid.communal.authentication.provider.passkey.config.PasskeyProperties;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.passkey.entity.PasskeyChallenge;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.Challenge;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import org.apache.commons.codec.binary.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PasskeyUtils {

    private static final Logger logger = LoggerFactory.getLogger(PasskeyUtils.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final SecureRandom secureRandom = new SecureRandom();
    private static final IdGeneratorFactory idGeneratorFactory = new IdGeneratorFactory();

    public static String parseAndValidateOrigin(String clientDataJSON, String expectedOrigin) {
        try {
            JsonNode clientData = objectMapper.readTree(clientDataJSON);
            String origin = clientData.get("origin").asText();

            if (!expectedOrigin.equals(origin)) {
                logger.warn("Origin mismatch. Expected: {}, Actual: {}", expectedOrigin, origin);
                throw new IllegalArgumentException("Origin validation failed");
            }

            return origin;
        } catch (Exception e) {
            logger.error("Failed to parse or validate origin from clientDataJSON", e);
            throw new RuntimeException("Origin validation failed", e);
        }
    }

    public static ServerProperty createServerProperty(String origin, String rpId, byte[] challenge) {
        return new ServerProperty(
                Origin.create(origin),
                rpId,
                new DefaultChallenge(challenge),
                null
        );
    }

    public static byte[] base64Decode(String encoded) {
        try {
            return Base64.decodeBase64(encoded);
        } catch (Exception e) {
            logger.error("Failed to decode base64 string: {}", encoded, e);
            throw new IllegalArgumentException("Invalid base64 encoding", e);
        }
    }

    public static String base64Encode(byte[] data) {
        return Base64.encodeBase64URLSafeString(data);
    }

    public static void validateNotEmpty(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be null or empty");
        }
    }

    public static void validateNotNull(Object value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " cannot be null");
        }
    }

    public static PasskeyChallenge generateChallenge(String userId, String challengeType, int challengeLength) {
        byte[] challenge = new byte[challengeLength];
        secureRandom.nextBytes(challenge);
        String challengeBase64 = Base64.encodeBase64URLSafeString(challenge);

        String challengeId = idGeneratorFactory.generate();
        PasskeyChallenge passkeyChallenge = new PasskeyChallenge(challengeId, challengeBase64, challengeType);
        passkeyChallenge.setUserId(userId);

        return passkeyChallenge;
    }

    public static Map<String, Object> buildRelyingPartyInfo(PasskeyProperties.RelyingParty relyingParty) {
        Map<String, Object> rp = new HashMap<>();
        rp.put("name", relyingParty.getName());
        rp.put("id", relyingParty.getId());
        if (relyingParty.getIcon() != null) {
            rp.put("icon", relyingParty.getIcon());
        }
        return rp;
    }

    public static Map<String, Object> buildUserInfo(String userId, String username, String displayName) {
        Map<String, Object> user = new HashMap<>();
        user.put("id", Base64.encodeBase64URLSafeString(userId.getBytes()));
        user.put("name", username);
        user.put("displayName", displayName);
        return user;
    }

    public static List<Map<String, Object>> buildPublicKeyCredentialParams(List<PublicKeyCredentialParameters> parameters) {
        List<Map<String, Object>> pubKeyCredParams = new ArrayList<>();
        for (PublicKeyCredentialParameters param : parameters) {
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("type", param.getType().getValue());
            paramMap.put("alg", param.getAlg().getValue());
            pubKeyCredParams.add(paramMap);
        }
        return pubKeyCredParams;
    }

    public static Map<String, Object> buildAuthenticatorSelection(PasskeyProperties.Authenticator authenticator) {
        Map<String, Object> authenticatorSelection = new HashMap<>();
        authenticatorSelection.put("authenticatorAttachment", authenticator.getAttachment());
        authenticatorSelection.put("userVerification", authenticator.getUserVerification());
        authenticatorSelection.put("requireResidentKey", authenticator.isRequireResidentKey());
        return authenticatorSelection;
    }

    public static List<Map<String, Object>> buildCredentialList(List<UserPasskey> passkeys) {
        List<Map<String, Object>> credentialList = new ArrayList<>();

        for (UserPasskey passkey : passkeys) {
            Map<String, Object> credentialMap = new HashMap<>();
            credentialMap.put("type", "public-key");
            credentialMap.put("id", passkey.getCredentialId());
            credentialList.add(credentialMap);
        }

        return credentialList;
    }

    public static ServerProperty createServerProperty(byte[] clientDataJSON, String challengeBase64,
                                                      PasskeyProperties.RelyingParty relyingParty,
                                                      ObjectConverter objectConverter) {
        try {
            String clientDataJSONString = new String(clientDataJSON, StandardCharsets.UTF_8);

            Map<String, Object> clientData = objectConverter.getJsonConverter().readValue(clientDataJSONString, Map.class);
            String actualOrigin = (String) clientData.get("origin");

            logger.debug("Actual origin from clientData: {}", actualOrigin);

            if (actualOrigin == null || actualOrigin.trim().isEmpty()) {
                throw new IllegalArgumentException("Passkey clientDataJSON origin is missing");
            }

            List<String> allowedOrigins = relyingParty.getAllowedOrigins();
            if (!allowedOrigins.contains(actualOrigin)) {
                throw new IllegalArgumentException(
                        "Passkey origin " + actualOrigin + " is not allowed");
            }

            Origin origin = new Origin(actualOrigin);
            String rpId = relyingParty.getId();
            Challenge challengeObj = new DefaultChallenge(Base64.decodeBase64(challengeBase64));

            return new ServerProperty(origin, rpId, challengeObj, null);

        } catch (Exception e) {
            logger.error("Failed to create ServerProperty: {}", e.getMessage(), e);
            throw new IllegalStateException("Unable to parse passkey clientDataJSON", e);
        }
    }
}
