package cn.tolim.brainid.communal.lock.config;

import cn.tolim.brainid.communal.lock.id.IdGenerator;
import cn.tolim.brainid.communal.lock.id.SnowflakeIdGenerator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties(IdGeneratorProperties.class)
public class IdGeneratorAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(IdGenerator.class)
    public IdGenerator idGenerator(IdGeneratorProperties properties) {
        return new SnowflakeIdGenerator(
                properties.getWorkerId(),
                properties.getDatacenterId(),
                properties.getEpoch());
    }
}
