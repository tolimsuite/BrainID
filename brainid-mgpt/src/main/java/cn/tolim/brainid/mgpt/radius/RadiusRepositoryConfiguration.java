package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.data.radius.JdbcRadiusAccountingQueryRepository;
import cn.tolim.brainid.communal.data.radius.JdbcRadiusClientRepository;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingQueryRepository;
import cn.tolim.brainid.communal.data.radius.RadiusClientRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
public class RadiusRepositoryConfiguration {

    @Bean
    RadiusClientRepository radiusClientRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcRadiusClientRepository(jdbcTemplate);
    }

    @Bean
    RadiusAccountingQueryRepository radiusAccountingQueryRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcRadiusAccountingQueryRepository(jdbcTemplate);
    }
}