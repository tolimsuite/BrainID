package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.data.risk.InMemoryFixedWindowRateLimiter;
import cn.tolim.brainid.communal.data.risk.IpRegionResolver;
import cn.tolim.brainid.communal.data.risk.RateLimiter;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import cn.tolim.brainid.communal.web.ip.IpRegionResolverAdapter;
import cn.tolim.brainid.communal.web.risk.RedisFixedWindowRateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class RiskInfrastructureAutoConfiguration {

    @Bean
    RateLimiter riskRateLimiter(
            RedisConnectionFactory redisConnFactory,
            @Value("${brainid.server.persistence}") int persistence) {
        if (persistence == ConstsPersistence.REDIS) {
            return new RedisFixedWindowRateLimiter(redisConnFactory);
        }
        return new InMemoryFixedWindowRateLimiter();
    }

    @Bean
    IpRegionResolver riskIpRegionResolver(IpLocationParser ipLocationParser) {
        return new IpRegionResolverAdapter(ipLocationParser);
    }
}