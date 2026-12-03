package cn.tolim.brainid.communal.crypto.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JwtKeySets {

    private JwtKeySets() {
    }

    public static Map<String, JWK> parse(String jwkSetString, String defaultKeyId) {
        if (jwkSetString == null || jwkSetString.isBlank()) {
            throw new IllegalArgumentException("JWK set must not be blank");
        }
        String value = jwkSetString.trim();
        List<JWK> keys;
        if (value.startsWith("{")) {
            if (value.contains("\"keys\"")) {
                try {
                    keys = JWKSet.parse(value).getKeys();
                } catch (ParseException e) {
                    throw new IllegalArgumentException("JWK set could not be parsed", e);
                }
            } else {
                try {
                    keys = List.of(JWK.parse(value));
                } catch (ParseException e) {
                    throw new IllegalArgumentException("JWK could not be parsed", e);
                }
            }
        } else {
            OctetSequenceKey key = new OctetSequenceKey.Builder(
                    Base64URL.encode(value.getBytes(StandardCharsets.UTF_8)))
                    .keyID(defaultKeyId)
                    .build();
            keys = List.of(key);
        }
        return index(keys, defaultKeyId);
    }

    public static Map<String, JWK> index(List<JWK> keys, String defaultKeyId) {
        if (keys == null || keys.isEmpty()) {
            throw new IllegalArgumentException("At least one JWK is required");
        }
        Map<String, JWK> indexed = new LinkedHashMap<>();
        for (JWK key : keys) {
            String keyId = key.getKeyID();
            if (keys.size() == 1 && defaultKeyId != null && !defaultKeyId.isBlank()) {
                keyId = defaultKeyId;
            }
            if (keyId == null || keyId.isBlank()) {
                try {
                    keyId = key.computeThumbprint().toString();
                } catch (JOSEException e) {
                    throw new IllegalArgumentException("JWK key id could not be determined", e);
                }
            }
            if (indexed.putIfAbsent(keyId, key) != null) {
                throw new IllegalArgumentException("Duplicate JWK key id: " + keyId);
            }
        }
        return Map.copyOf(indexed);
    }
}
