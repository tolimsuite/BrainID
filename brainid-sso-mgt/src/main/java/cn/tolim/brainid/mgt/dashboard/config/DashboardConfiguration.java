package cn.tolim.brainid.mgt.dashboard.config;

import java.time.Clock;

import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper;
import cn.tolim.brainid.mgt.dashboard.service.DashboardService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = DashboardMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class DashboardConfiguration {

    @Bean
    public DashboardService dashboardService(DashboardMapper mapper, Clock clock) {
        return new DashboardService(mapper, clock);
    }
}