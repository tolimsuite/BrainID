package cn.tolim.brainid.communal.authentication.core.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.impl.SessionManagerImpl;
import cn.tolim.brainid.communal.authentication.core.web.HttpSessionListenerAdapter;
import cn.tolim.brainid.communal.authentication.core.web.SavedRequestAwareAuthenticationSuccessHandler;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfiguration
public class SessionAutoConfiguration {
    private static final Logger _logger =
            LoggerFactory.getLogger(SessionAutoConfiguration.class);

    @Bean(name = "savedRequestSuccessHandler")
    SavedRequestAwareAuthenticationSuccessHandler
    savedRequestAwareAuthenticationSuccessHandler() {
        return new SavedRequestAwareAuthenticationSuccessHandler();
    }

    @Bean
    SessionManager sessionManager(
            @Value("${brainid.server.persistence}") int persistence,
            JdbcTemplate jdbcTemplate,
            RedisConnectionFactory redisConnFactory,
            @Value("${brainid.auth.session.timeout:1800}") int timeout
    ) {
        _logger.debug("session timeout {}", timeout);
        return new SessionManagerImpl(
                persistence, jdbcTemplate, redisConnFactory, timeout);
    }

    @Bean
    HttpSessionListenerAdapter httpSessionListenerAdapter() {
        return new HttpSessionListenerAdapter();
    }

}
