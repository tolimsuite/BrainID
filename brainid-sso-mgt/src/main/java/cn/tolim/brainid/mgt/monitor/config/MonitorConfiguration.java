package cn.tolim.brainid.mgt.monitor.config;

import javax.sql.DataSource;

import cn.tolim.brainid.mgt.monitor.service.HostMetricsSampler;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
import cn.tolim.brainid.mgt.monitor.service.RedisMetricsSampler;
import cn.tolim.brainid.mgt.monitor.service.RedisMonitorService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class MonitorConfiguration {

    @Bean
    public HostMetricsSampler hostMetricsSampler() {
        return new HostMetricsSampler();
    }

    @Bean
    public RedisMetricsSampler redisMetricsSampler(StringRedisTemplate redisTemplate) {
        return new RedisMetricsSampler(redisTemplate);
    }

    @Bean
    public RedisMonitorService redisMonitorService(
            RedisMetricsSampler sampler, StringRedisTemplate redisTemplate) {
        return new RedisMonitorService(sampler, redisTemplate);
    }

    @Bean
    public HostMonitorService hostMonitorService(
            HostMetricsSampler sampler, DataSource dataSource, StringRedisTemplate redisTemplate) {
        return new HostMonitorService(sampler, dataSource, redisTemplate);
    }
}