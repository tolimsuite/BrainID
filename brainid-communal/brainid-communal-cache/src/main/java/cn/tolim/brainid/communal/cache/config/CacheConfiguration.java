package cn.tolim.brainid.communal.cache.config;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.store.RedisCache;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
public class CacheConfiguration {

    @Bean
    public Cache cache(StringRedisTemplate redisTemplate, JsonMapper jsonMapper) {
        return new RedisCache(redisTemplate, jsonMapper);
    }
}