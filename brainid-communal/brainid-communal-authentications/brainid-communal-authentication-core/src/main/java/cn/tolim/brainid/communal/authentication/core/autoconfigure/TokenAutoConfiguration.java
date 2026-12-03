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

}
