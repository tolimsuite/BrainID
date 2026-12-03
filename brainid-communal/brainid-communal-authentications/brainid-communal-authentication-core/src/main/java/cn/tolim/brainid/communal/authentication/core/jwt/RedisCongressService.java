package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RedisCongressService implements CongressService {
    public static final String PREFIX = "brainid:congress:";
    private static final Logger logger = LoggerFactory.getLogger(RedisCongressService.class);
    protected int validitySeconds = 60 * 3;
    RedisConnectionFactory connectionFactory;

    public RedisCongressService(
            RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public RedisCongressService() {

    }

    public void setConnectionFactory(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void store(String congress, AuthJwt authJwt) {
        RedisConnection conn = connectionFactory.getConnection();
        conn.setexObject(PREFIX + congress, validitySeconds, authJwt);
        conn.close();
    }

    @Override
    public AuthJwt remove(String congress) {
        logger.debug("remove congress {}", congress);
        RedisConnection conn = connectionFactory.getConnection();
        AuthJwt authJwt = conn.getObject(PREFIX + congress);
        conn.delete(PREFIX + congress);
        conn.close();
        return authJwt;
    }

    @Override
    public AuthJwt get(String congress) {
        RedisConnection conn = connectionFactory.getConnection();
        AuthJwt authJwt = conn.getObject(PREFIX + congress);
        conn.close();
        return authJwt;
    }

    @Override
    public AuthJwt consume(String congress) {
        RedisConnection conn = connectionFactory.getConnection();
        AuthJwt authJwt = conn.getObject(PREFIX + congress);
        conn.delete(PREFIX + congress);
        conn.close();
        return authJwt;
    }

}
