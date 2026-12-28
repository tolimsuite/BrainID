package cn.tolim.brainid.oapi.sdk.store;

import cn.tolim.brainid.oapi.sdk.error.StorageError;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe in-memory TTL revocation and jti deduplication store. */
public class InMemoryRevocationStore implements RevocationStore {
    private final Map<String, Long> revokedSids = new ConcurrentHashMap<>();
    private final Map<String, Long> revokedSubjects = new ConcurrentHashMap<>();
    private final Map<String, Long> revokedJtis = new ConcurrentHashMap<>();
    private final Map<String, Long> seenJtis = new ConcurrentHashMap<>();
    private final AtomicLong operations = new AtomicLong();
    private volatile Clock clock;

    public InMemoryRevocationStore() {
        this(Clock.systemUTC());
    }

    public InMemoryRevocationStore(Clock clock) {
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /** Aligns expiry calculations with the SDK clock. */
    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private void mark(Map<String, Long> map, String key, long ttlSeconds) {
        if (key == null || key.isEmpty()) {
            return;
        }
        map.put(key, now() + Math.max(0L, ttlSeconds));
        maybeCleanup();
    }

    private boolean isMarked(Map<String, Long> map, String key) {
        if (key == null || key.isEmpty()) {
            return false;
        }
        long now = now();
        Long expiry = map.get(key);
        if (expiry == null) {
            return false;
        }
        if (expiry <= now) {
            map.remove(key, expiry);
            return false;
        }
        return true;
    }

    private void maybeCleanup() {
        long count = operations.incrementAndGet();
        int total = revokedSids.size() + revokedSubjects.size() + revokedJtis.size() + seenJtis.size();
        if ((count & 0x7FL) == 0 || total > 4096) {
            cleanupExpired();
        }
    }

    public void cleanupExpired() {
        long now = now();
        sweep(revokedSids, now);
        sweep(revokedSubjects, now);
        sweep(revokedJtis, now);
        sweep(seenJtis, now);
    }

    private void sweep(Map<String, Long> map, long now) {
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            if (entry.getValue() <= now) {
                map.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    @Override
    public void markRevokedSid(String sid, long ttlSeconds) {
        mark(revokedSids, sid, ttlSeconds);
    }

    @Override
    public boolean revokedSid(String sid) {
        return isMarked(revokedSids, sid);
    }

    @Override
    public void markRevokedSubject(String subject, long ttlSeconds) {
        mark(revokedSubjects, subject, ttlSeconds);
    }

    @Override
    public boolean revokedSubject(String subject) {
        return isMarked(revokedSubjects, subject);
    }

    @Override
    public void markRevokedJti(String jti, long ttlSeconds) {
        mark(revokedJtis, jti, ttlSeconds);
    }

    @Override
    public boolean revokedJti(String jti) {
        return isMarked(revokedJtis, jti);
    }

    @Override
    public boolean markJtiSeen(String jti, long ttlSeconds) {
        if (jti == null || jti.isEmpty()) {
            throw new StorageError("jti must not be empty");
        }
        long expiresAt = now() + Math.max(0L, ttlSeconds);
        while (true) {
            long now = now();
            Long existing = seenJtis.get(jti);
            if (existing != null) {
                if (existing > now) {
                    return false;
                }
                if (seenJtis.replace(jti, existing, expiresAt)) {
                    maybeCleanup();
                    return true;
                }
            } else if (seenJtis.putIfAbsent(jti, expiresAt) == null) {
                maybeCleanup();
                return true;
            }
        }
    }
}
