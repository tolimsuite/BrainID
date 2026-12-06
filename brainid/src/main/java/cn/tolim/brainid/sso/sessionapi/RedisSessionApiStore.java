package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import redis.clients.jedis.params.SetParams;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

public class RedisSessionApiStore implements SessionApiStore {

    public static final String KEY_PREFIX = "brainid:session:api:";
    static final String COMPLETION_CLAIM_SUFFIX = ":completion";
    private static final int COMPLETION_CLAIM_TTL_SECONDS = 30;

    private final RedisConnectionFactory connectionFactory;
    private final Clock clock;

    public RedisSessionApiStore(RedisConnectionFactory connectionFactory, Clock clock) {
        this.connectionFactory = connectionFactory;
        this.clock = clock;
    }

    @Override
    public void save(SessionIntent intent) {
        long remaining = Duration.between(clock.instant(), intent.expiresAt()).toSeconds();
        if (remaining <= 0) {
            return;
        }
        RedisConnection connection = connectionFactory.getConnection();
        try {
            connection.setexObject(key(intent.sessionId()), (int) remaining, intent);
        } finally {
            connection.close();
        }
    }

    @Override
    public Optional<SessionIntent> find(String sessionId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            SessionIntent intent = connection.getObject(key(sessionId));
            if (intent == null) {
                return Optional.empty();
            }
            if (intent.isExpired(clock.instant())) {
                connection.delete(key(sessionId));
                return Optional.empty();
            }
            return Optional.of(intent);
        } finally {
            connection.close();
        }
    }

    @Override
    public boolean tryClaimCompletion(String sessionId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            // The expiring marker serializes submits across instances even if a holder dies mid-flight.
            String claimed = connection.getConn().set(claimKey(sessionId), "1",
                    SetParams.setParams().nx().ex(COMPLETION_CLAIM_TTL_SECONDS));
            return claimed != null;
        } finally {
            connection.close();
        }
    }

    @Override
    public void releaseCompletionClaim(String sessionId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            connection.delete(claimKey(sessionId));
        } finally {
            connection.close();
        }
    }

    @Override
    public void delete(String sessionId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            connection.delete(key(sessionId));
        } finally {
            connection.close();
        }
    }

    private String key(String sessionId) {
        return KEY_PREFIX + sessionId;
    }

    private String claimKey(String sessionId) {
        return key(sessionId) + COMPLETION_CLAIM_SUFFIX;
    }
}