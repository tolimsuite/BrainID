package cn.tolim.brainid.communal.authentication.core.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.jwt.*;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthTokenRefreshPoint;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import com.nimbusds.jose.JOSEException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import redis.clients.jedis.Jedis;

@AutoConfiguration
public class TokenAutoConfiguration {
    private static final Logger _logger =
            LoggerFactory.getLogger(TokenAutoConfiguration.class);

    @Bean
    AuthTokenService authTokenService(
            AuthJwkConfig authJwkConfig,
            RedisConnectionFactory redisConnFactory,
            MomentaryService momentaryService,
            AuthRefreshTokenService refreshTokenService,
            @Value("${brainid.server.persistence}") int persistence) throws JOSEException {
        validatePersistence(persistence, redisConnFactory);
        CongressService congressService;
        _logger.debug("cache persistence {}", persistence);
        if (persistence == ConstsPersistence.REDIS) {
            congressService = new RedisCongressService(redisConnFactory);
        } else {
            congressService = new InMemoryCongressService();
        }

        return new AuthTokenService(
                authJwkConfig,
                congressService,
                momentaryService,
                refreshTokenService
        );
    }

    @Bean
    RefreshTokenRegistry refreshTokenRegistry(
            AuthJwkConfig authJwkConfig,
            RedisConnectionFactory redisConnFactory,
            @Value("${brainid.server.persistence}") int persistence) {
        validatePersistence(persistence, redisConnFactory);
        if (persistence == ConstsPersistence.REDIS) {
            return new RedisRefreshTokenRegistry(
                    redisConnFactory, authJwkConfig.getRefreshExpires());
        }
        return new InMemoryRefreshTokenRegistry(authJwkConfig.getRefreshExpires());
    }

    @Bean
    AuthRefreshTokenService refreshTokenService(
            AuthJwkConfig authJwkConfig,
            RefreshTokenRegistry refreshTokenRegistry) throws JOSEException {
        return new AuthRefreshTokenService(authJwkConfig, refreshTokenRegistry);
    }

    @Bean
    @ConditionalOnBean(SessionManager.class)
    @ConditionalOnWebApplication(
            type = ConditionalOnWebApplication.Type.SERVLET)
    AuthTokenRefreshPoint authTokenRefreshPoint(
            AuthTokenService authTokenService,
            AuthRefreshTokenService refreshTokenService,
            SessionManager sessionManager) {
        return new AuthTokenRefreshPoint(
                authTokenService, refreshTokenService, sessionManager);
    }

    static void validatePersistence(int persistence, RedisConnectionFactory redisConnFactory) {
        if (persistence == ConstsPersistence.JDBC) {
            throw new IllegalStateException(
                    "brainid.server.persistence=1 (JDBC) is not supported: congress tickets, "
                            + "refresh tokens and sessions have no JDBC store. Use 2 (Redis) for "
                            + "shared state across OAuth and management nodes, or 0 (in-memory) "
                            + "for single-process development and tests.");
        }
        if (persistence == ConstsPersistence.REDIS) {
            // Fail fast instead of starting with lazy Redis connections.
            try (Jedis jedis = redisConnFactory.open()) {
                jedis.ping();
            } catch (RuntimeException exception) {
                throw new IllegalStateException(
                        "brainid.server.persistence=2 (Redis) requires a reachable Redis at "
                                + redisConnFactory.getHostName() + ":"
                                + redisConnFactory.getPort()
                                + "; start Redis or configure REDIS_HOST, REDIS_PORT and "
                                + "REDIS_PWD", exception);
            }
            return;
        }
        if (persistence == ConstsPersistence.INMEMORY) {
            _logger.warn("brainid.server.persistence=0 keeps sessions, congress tickets and "
                    + "refresh tokens in process memory; OAuth and management nodes will not share "
                    + "login state");
        }
    }

}
