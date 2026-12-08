package cn.tolim.brainid.mgt.monitor.config;

import java.time.Clock;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.core.ipregion.IpRegionResolver;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogRecorder;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogService;
import cn.tolim.brainid.mgt.monitor.service.HostMetricsSampler;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
import cn.tolim.brainid.mgt.monitor.service.RedisMetricsSampler;
import cn.tolim.brainid.mgt.monitor.service.RedisMonitorService;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestLogFilter;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@MapperScan(basePackageClasses = ApiRequestLogMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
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

    @Bean
    public IpRegionResolver ipRegionResolver() {
        return IpRegionResolver.fromClasspath();
    }

    @Bean
    public ApiRequestLogRecorder apiRequestLogRecorder(
            ApiRequestLogMapper mapper, IpRegionResolver ipRegionResolver, CryptoFacade crypto, Clock clock) {
        return new ApiRequestLogRecorder(mapper, ipRegionResolver, crypto, clock);
    }

    @Bean
    public ApiRequestLogFilter apiRequestLogFilter(ApiRequestLogRecorder recorder) {
        return new ApiRequestLogFilter(recorder);
    }

    @Bean
    public ApiRequestLogService apiRequestLogService(
            ApiRequestLogMapper mapper, CryptoFacade crypto, Clock clock) {
        return new ApiRequestLogService(mapper, crypto, clock);
    }
}