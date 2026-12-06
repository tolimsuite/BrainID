package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import redis.clients.jedis.JedisPoolConfig;

import java.time.Duration;

@AutoConfiguration
@EnableConfigurationProperties(RedisProperties.class)
public class RedisAutoConfiguration {
    static final Logger _logger = LoggerFactory.getLogger(RedisAutoConfiguration.class);

    @Bean
    RedisConnectionFactory redisConnFactory(
            RedisProperties properties,
            @Value("${spring.redis.timeout:10000}")
            int timeout,
            @Value("${spring.redis.lettuce.pool.max-active:-1}")
            int maxActive,
            @Value("${spring.redis.jedis.pool.max-wait:1000}")
            int maxWait,
            @Value("${spring.redis.jedis.pool.max-idle:100}")
            int maxIdle,
            @Value("${spring.redis.lettuce.pool.min-idle:0}")
            int minIdle) {
        RedisProperties resolved = properties.resolve();
        _logger.debug("redisConnFactory init .");
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setHostName(resolved.host());
        factory.setPort(resolved.port());
        factory.setDatabase(resolved.database());
        factory.setPassword(resolved.password());
        factory.setSentinelMaster(resolved.sentinel().master());
        factory.setSentinelNodes(resolved.sentinel().nodes());
        factory.setTimeOut(timeout);

        JedisPoolConfig poolConfig = new JedisPoolConfig();
        poolConfig.setMaxIdle(maxIdle);
        poolConfig.setMinIdle(minIdle);
        poolConfig.setMaxTotal(maxActive);
        poolConfig.setMaxWait(Duration.ofMillis(maxWait));

        factory.setPoolConfig(poolConfig);

        return factory;
    }

}
