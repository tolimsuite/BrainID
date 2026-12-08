package cn.tolim.brainid.mgt.monitor.config;

import javax.sql.DataSource;

import cn.tolim.brainid.mgt.monitor.service.HostMetricsSampler;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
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
    public HostMonitorService hostMonitorService(
            HostMetricsSampler sampler, DataSource dataSource, StringRedisTemplate redisTemplate) {
        return new HostMonitorService(sampler, dataSource, redisTemplate);
    }
}