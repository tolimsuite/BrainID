package cn.tolim.brainid.communal.protocol.oauth20.dpop;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class RedisDpopReplayGuard implements DpopReplayGuard {

    private static final Logger _logger = LoggerFactory.getLogger(RedisDpopReplayGuard.class);

    private final RedisConnectionFactory connectionFactory;

    public RedisDpopReplayGuard(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public boolean register(String jti, Instant issuedAt) {
        String key = OAuth2Constants.DPOP.REPLAY_KEY_PREFIX + jti;
        RedisConnection connection = connectionFactory.getConnection();
        try {
            Long stored = connection.getConn().setnx(key, "1");
            if (stored != null && stored == 1L) {
                connection.expire(key, OAuth2Constants.DPOP.REPLAY_MARKER_SECONDS);
                return true;
            }
            _logger.debug("DPoP proof replay marker already present for jti {}", jti);
            return false;
        } finally {
            connection.close();
        }
    }
}