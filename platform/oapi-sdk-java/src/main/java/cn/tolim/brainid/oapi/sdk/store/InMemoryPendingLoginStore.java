package cn.tolim.brainid.oapi.sdk.store;

import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe in-memory pending login store with TTL cleanup. */
public class InMemoryPendingLoginStore implements PendingLoginStore {
    private final Map<String, PendingLogin> pending = new ConcurrentHashMap<>();
    private final AtomicLong operations = new AtomicLong();
    private volatile Clock clock;

    public InMemoryPendingLoginStore() {
        this(Clock.systemUTC());
    }

    public InMemoryPendingLoginStore(Clock clock) {
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /** Aligns expiry checks with the SDK clock. */
    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    @Override
    public void save(PendingLogin pendingLogin) {
        if (pendingLogin == null || pendingLogin.getState() == null || pendingLogin.getState().isEmpty()) {
            throw new StorageError("invalid pending login");
        }
        pending.put(pendingLogin.getState(), pendingLogin);
        maybeCleanup();
    }

    @Override
    public PendingLogin consume(String state) {
        if (state == null || state.isEmpty()) {
            return null;
        }
        PendingLogin login = pending.remove(state);
        maybeCleanup();
        if (login == null) {
            return null;
        }
        if (login.getExpiresAt() <= now()) {
            return null;
        }
        return login;
    }

    @Override
    public PendingLogin consumeByRequestId(String requestId) {
        if (requestId == null || requestId.isEmpty()) {
            return null;
        }
        PendingLogin matched = null;
        for (Map.Entry<String, PendingLogin> entry : pending.entrySet()) {
            PendingLogin value = entry.getValue();
            if (requestId.equals(value.getRequestId()) && pending.remove(entry.getKey(), value)) {
                matched = value;
                break;
            }
        }
        maybeCleanup();
        if (matched == null || matched.getExpiresAt() <= now()) {
            return null;
        }
        return matched;
    }

    private void maybeCleanup() {
        long count = operations.incrementAndGet();
        if ((count & 0x3FL) == 0 || pending.size() > 1024) {
            cleanupExpired();
        }
    }

    @Override
    public void cleanupExpired() {
        long now = now();
        for (Map.Entry<String, PendingLogin> entry : pending.entrySet()) {
            if (entry.getValue().getExpiresAt() <= now) {
                pending.remove(entry.getKey(), entry.getValue());
            }
        }
    }
}
