package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.JwksClient;
import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.PendingLoginStore;
import cn.tolim.brainid.oapi.sdk.store.RevocationStore;
import cn.tolim.brainid.oapi.sdk.store.SessionStore;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/** Runtime context shared by protocol implementations. */
public final class ProtocolContext {
    private final Config config;
    private final SessionStore sessionStore;
    private final RevocationStore revocationStore;
    private final PendingLoginStore pendingLoginStore;
    private final Clock clock;
    private final HttpSupport http;
    private final JwksClient jwksClient;

    public ProtocolContext(Config config, SessionStore sessionStore, RevocationStore revocationStore,
                           PendingLoginStore pendingLoginStore, Clock clock, HttpSupport http,
                           JwksClient jwksClient) {
        this.config = config;
        this.sessionStore = sessionStore;
        this.revocationStore = revocationStore;
        this.pendingLoginStore = pendingLoginStore;
        this.clock = clock;
        this.http = http;
        this.jwksClient = jwksClient;
    }

    public Config getConfig() {
        return config;
    }

    public SessionStore getSessionStore() {
        return sessionStore;
    }

    public RevocationStore getRevocationStore() {
        return revocationStore;
    }

    public PendingLoginStore getPendingLoginStore() {
        return pendingLoginStore;
    }

    public Clock getClock() {
        return clock;
    }

    public HttpSupport getHttp() {
        return http;
    }

    public JwksClient getJwksClient() {
        return jwksClient;
    }

    public long now() {
        return clock.instant().getEpochSecond();
    }

    public void savePending(PendingLogin pending) {
        try {
            pendingLoginStore.save(pending);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("pending login store failure", e);
        }
    }

    public PendingLogin consumePending(String state) {
        try {
            return pendingLoginStore.consume(state);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("pending login store failure", e);
        }
    }

    public PendingLogin consumePendingByRequestId(String requestId) {
        try {
            return pendingLoginStore.consumeByRequestId(requestId);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("pending login store failure", e);
        }
    }

    public PendingLogin consumePendingByStateCookieHash(String cookieHash) {
        try {
            return pendingLoginStore.consumeByStateCookieHash(cookieHash);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("pending login store failure", e);
        }
    }

    public Session createAndSaveSession(String subject, String sid, String idToken, String accessToken,
                                        String refreshToken, Map<String, Object> claims) {
        long now = now();
        Session session = new Session(
                UUID.randomUUID().toString(),
                subject,
                sid,
                idToken,
                accessToken,
                refreshToken,
                claims,
                now,
                now,
                now + config.getSessionTtlSeconds());
        try {
            sessionStore.save(session);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("session store failure", e);
        }
        return session;
    }
}
