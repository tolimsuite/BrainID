package cn.tolim.brainid.communal.authentication.core.jwt;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class InMemoryRefreshTokenRegistry implements RefreshTokenRegistry {

    private final ConcurrentHashMap<String, Entry> currentTokens = new ConcurrentHashMap<>();
    private final long validityMillis;

    public InMemoryRefreshTokenRegistry(int validitySeconds) {
        this.validityMillis = Math.max(1, validitySeconds) * 1000L;
    }

    @Override
    public void register(String sessionId, String tokenId) {
        currentTokens.put(sessionId, new Entry(tokenId, expiresAt()));
    }

    @Override
    public boolean rotate(String sessionId, String currentTokenId, String nextTokenId) {
        AtomicBoolean rotated = new AtomicBoolean(false);
        currentTokens.compute(sessionId, (key, entry) -> {
            long now = System.currentTimeMillis();
            if (entry == null || entry.expiresAt() <= now) {
                return null;
            }
            if (!entry.tokenId().equals(currentTokenId)) {
                return entry;
            }
            rotated.set(true);
            return new Entry(nextTokenId, now + validityMillis);
        });
        return rotated.get();
    }

    @Override
    public void revoke(String sessionId) {
        currentTokens.remove(sessionId);
    }

    private long expiresAt() {
        return System.currentTimeMillis() + validityMillis;
    }

    private record Entry(String tokenId, long expiresAt) {
    }
}
