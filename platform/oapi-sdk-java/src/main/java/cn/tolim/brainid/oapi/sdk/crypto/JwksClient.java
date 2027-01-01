package cn.tolim.brainid.oapi.sdk.crypto;

import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;

import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** JWKS fetching/caching and RS256 signature verification. */
public final class JwksClient {
    static final class RsaJwk {
        private final String kid;
        private final RSAPublicKey publicKey;

        RsaJwk(String kid, RSAPublicKey publicKey) {
            this.kid = kid;
            this.publicKey = publicKey;
        }

        String kid() {
            return kid;
        }

        RSAPublicKey publicKey() {
            return publicKey;
        }
    }

    private static final class CacheEntry {
        private final List<RsaJwk> keys;
        private final long fetchedAt;

        CacheEntry(List<RsaJwk> keys, long fetchedAt) {
            this.keys = keys;
            this.fetchedAt = fetchedAt;
        }
    }

    private final HttpSupport http;
    private final Clock clock;
    private final long cacheTtlSeconds;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public JwksClient(HttpSupport http, Clock clock, long cacheTtlSeconds) {
        this.http = http;
        this.clock = clock;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    List<RsaJwk> keys(String jwksUri, boolean forceRefresh) {
        CacheEntry entry = cache.get(jwksUri);
        if (!forceRefresh && entry != null && isFresh(entry)) {
            return entry.keys;
        }
        Object lock = locks.computeIfAbsent(jwksUri, key -> new Object());
        synchronized (lock) {
            entry = cache.get(jwksUri);
            if (!forceRefresh && entry != null && isFresh(entry)) {
                return entry.keys;
            }
            List<RsaJwk> keys = fetch(jwksUri);
            cache.put(jwksUri, new CacheEntry(keys, now()));
            return keys;
        }
    }

    private boolean isFresh(CacheEntry entry) {
        return cacheTtlSeconds > 0 && now() - entry.fetchedAt < cacheTtlSeconds;
    }

    private List<RsaJwk> fetch(String jwksUri) {
        HttpSupport.Result result;
        try {
            result = http.get(jwksUri, Map.of("Accept", "application/json"));
        } catch (HttpSupport.TransportException | IllegalArgumentException e) {
            throw new ServerError("JWKS fetch failed: " + e.getMessage());
        }
        if (!result.isSuccessful()) {
            throw new ServerError("JWKS endpoint returned HTTP " + result.status());
        }
        Object document;
        try {
            document = Json.parse(result.text());
        } catch (RuntimeException e) {
            throw new ServerError("invalid JWKS document");
        }
        Map<String, Object> root = Json.asObject(document);
        if (root == null) {
            throw new ServerError("invalid JWKS document");
        }
        List<?> keyValues;
        if (root.containsKey("keys")) {
            Object keysValue = root.get("keys");
            if (!(keysValue instanceof List<?> list)) {
                throw new ServerError("invalid JWKS keys field");
            }
            keyValues = list;
        } else if (root.containsKey("kty")) {
            keyValues = List.of(root);
        } else {
            throw new ServerError("invalid JWKS document");
        }
        List<RsaJwk> keys = new ArrayList<>();
        for (Object keyValue : keyValues) {
            Map<String, Object> jwk = Json.asObject(keyValue);
            if (jwk == null) {
                continue;
            }
            Object kty = jwk.get("kty");
            if (!(kty instanceof String) || !"RSA".equals(kty)) {
                continue;
            }
            Object nValue = jwk.get("n");
            Object eValue = jwk.get("e");
            if (!(nValue instanceof String n) || !(eValue instanceof String e)) {
                continue;
            }
            try {
                BigInteger modulus = new BigInteger(1, Crypto.base64UrlDecode(n));
                BigInteger exponent = new BigInteger(1, Crypto.base64UrlDecode(e));
                KeyFactory factory = KeyFactory.getInstance("RSA");
                PublicKey publicKey = factory.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                if (!(publicKey instanceof RSAPublicKey rsaPublicKey)) {
                    continue;
                }
                String kid = jwk.get("kid") instanceof String kidString && !kidString.isEmpty()
                        ? kidString : null;
                keys.add(new RsaJwk(kid, rsaPublicKey));
            } catch (Exception ignored) {
                // Skip malformed key entries; if none remain verification fails closed.
            }
        }
        return Collections.unmodifiableList(keys);
    }

    /**
     * Verifies an RS256 signature against the configured JWKS URI, refreshing once
     * when the matching key is not found or no key verifies a signature.
     */
    public void verify(JwtCodec.DecodedJwt jwt, String jwksUri) {
        String alg = jwt.headerString("alg");
        if (!"RS256".equals(alg)) {
            throw new InvalidToken("unsupported jwt algorithm");
        }
        boolean hasKid = jwt.header().containsKey("kid");
        String kid = null;
        if (hasKid) {
            Object kidValue = jwt.header().get("kid");
            if (!(kidValue instanceof String kidString) || kidString.isEmpty()) {
                throw new InvalidToken("invalid jwt kid");
            }
            kid = kidString;
        }
        List<RsaJwk> keys = keys(jwksUri, false);
        if (hasKid) {
            List<RsaJwk> matching = matchingKid(keys, kid);
            if (verifyAny(jwt, matching)) {
                return;
            }
            List<RsaJwk> refreshed = keys(jwksUri, true);
            List<RsaJwk> refreshedMatching = matchingKid(refreshed, kid);
            if (refreshedMatching.isEmpty()) {
                throw new InvalidToken("unknown signing key");
            }
            if (verifyAny(jwt, refreshedMatching)) {
                return;
            }
            throw new InvalidToken("signature verification failed");
        }
        if (verifyAny(jwt, keys)) {
            return;
        }
        List<RsaJwk> refreshed = keys(jwksUri, true);
        if (verifyAny(jwt, refreshed)) {
            return;
        }
        throw new InvalidToken("signature verification failed");
    }

    private List<RsaJwk> matchingKid(List<RsaJwk> keys, String kid) {
        List<RsaJwk> result = new ArrayList<>();
        if (kid == null || kid.isEmpty()) {
            return result;
        }
        for (RsaJwk key : keys) {
            if (kid.equals(key.kid())) {
                result.add(key);
            }
        }
        return result;
    }

    private boolean verifyAny(JwtCodec.DecodedJwt jwt, List<RsaJwk> keys) {
        for (RsaJwk key : keys) {
            if (verifyWithKey(jwt, key)) {
                return true;
            }
        }
        return false;
    }

    private boolean verifyWithKey(JwtCodec.DecodedJwt jwt, RsaJwk key) {
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(key.publicKey());
            verifier.update(jwt.signingInput());
            return verifier.verify(jwt.signature());
        } catch (Exception e) {
            return false;
        }
    }
}
