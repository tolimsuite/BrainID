package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ActionHttpPayload(
        String userId,
        String username,
        String appId,
        String clientId,
        List<String> scopes,
        Map<String, Object> claims) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SIGNATURE_PREFIX = "sha256=";

    public ActionHttpPayload {
        scopes = List.copyOf(scopes);
        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    public static ActionHttpPayload forClient(UserInfo user, String clientId,
                                              Collection<String> scopes,
                                              Map<String, Object> claims) {
        return new ActionHttpPayload(user.getId(), user.getUsername(), clientId, clientId,
                List.copyOf(scopes), claims);
    }

    public String body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("username", username);
        body.put("appId", appId);
        body.put("clientId", clientId);
        body.put("scopes", scopes);
        body.put("claims", claims);
        try {
            return MAPPER.writeValueAsString(body);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize the action hook payload", exception);
        }
    }

    public String signature(String secret, long timestampSeconds) {
        // The timestamp is signed with the body so a captured request cannot be replayed later.
        byte[] signed = (timestampSeconds + "." + body()).getBytes(StandardCharsets.UTF_8);
        byte[] mac = CryptoFacade.hmac("HMAC-SHA256", secret.getBytes(StandardCharsets.UTF_8),
                signed);
        return SIGNATURE_PREFIX + HexUtils.bytes2HexString(mac);
    }
}