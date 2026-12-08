package cn.tolim.brainid.protocol.core.config;

import cn.tolim.brainid.protocol.core.persistence.MybatisProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.core.persistence.ProtocolClientConfigMapper;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.core.service.ProtocolClientConfigService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = ProtocolClientConfigMapper.class)
public class ProtocolCoreConfiguration {

    @Bean
    public ProtocolClientConfigRepository protocolClientConfigRepository(ProtocolClientConfigMapper configs) {
        return new MybatisProtocolClientConfigRepository(configs);
    }

    @Bean
    public ProtocolClientConfigService protocolClientConfigService(ProtocolClientConfigRepository repository) {
        return new ProtocolClientConfigService(repository);
    }
}