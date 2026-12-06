package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class SessionApiConfiguration {

    @Bean
    SessionApiStore sessionApiStore(RedisConnectionFactory redisConnectionFactory,
                                    Clock clock,
                                    @Value("${brainid.server.persistence}") int persistence) {
        if (persistence == ConstsPersistence.REDIS) {
            return new RedisSessionApiStore(redisConnectionFactory, clock);
        }
        return new InMemorySessionApiStore(clock);
    }
}