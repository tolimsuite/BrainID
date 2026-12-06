package cn.tolim.brainid.communal.authentication.core.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.impl.SessionManagerImpl;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyStore;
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
    SessionPolicyStore sessionPolicyStore(JdbcTemplate jdbcTemplate) {
        return new SessionPolicyStore(jdbcTemplate);
    }

    @Bean
    SessionPolicyProvider sessionPolicyProvider(
            SessionPolicyStore sessionPolicyStore,
            @Value("${brainid.auth.session.policy.max-concurrent:5}") int maxConcurrent,
            @Value("${brainid.auth.session.policy.idle-timeout-seconds:1800}") long idleTimeoutSeconds,
            @Value("${brainid.auth.session.policy.absolute-timeout-seconds:28800}")
            long absoluteTimeoutSeconds
    ) {
        return new SessionPolicyProvider(
                sessionPolicyStore, maxConcurrent, idleTimeoutSeconds, absoluteTimeoutSeconds);
    }

    @Bean
    SessionManager sessionManager(
            @Value("${brainid.server.persistence}") int persistence,
            JdbcTemplate jdbcTemplate,
            RedisConnectionFactory redisConnFactory,
            @Value("${brainid.auth.session.timeout:1800}") int timeout,
            SessionPolicyProvider sessionPolicyProvider
    ) {
        _logger.debug("session timeout {}", timeout);
        return new SessionManagerImpl(
                persistence, jdbcTemplate, redisConnFactory, timeout, sessionPolicyProvider);
    }

    @Bean
    HttpSessionListenerAdapter httpSessionListenerAdapter() {
        return new HttpSessionListenerAdapter();
    }

}