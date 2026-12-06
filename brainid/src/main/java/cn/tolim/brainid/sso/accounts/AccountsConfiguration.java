package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AccountsConfiguration {

    @Bean
    DeviceIdentifier deviceIdentifier() {
        return new DeviceIdentifier();
    }

    @Bean
    DeviceAccountStore deviceAccountStore(
            RedisConnectionFactory redisConnectionFactory,
            @Value("${brainid.server.persistence}") int persistence) {
        if (persistence == ConstsPersistence.REDIS) {
            return new RedisDeviceAccountStore(redisConnectionFactory);
        }
        return new InMemoryDeviceAccountStore();
    }
}