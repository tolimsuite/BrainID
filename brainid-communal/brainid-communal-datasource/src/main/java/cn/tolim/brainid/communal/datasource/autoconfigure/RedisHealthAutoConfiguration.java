package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisHealthProbe;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = RedisAutoConfiguration.class)
@ConditionalOnProperty(prefix = "brainid.redis", name = "health-enabled", havingValue = "true")
public class RedisHealthAutoConfiguration {

    @Bean
    RedisHealthProbe redisHealthProbe(RedisConnectionFactory redisConnFactory) {
        return new RedisHealthProbe(redisConnFactory);
    }
}
