package cn.tolim.brainid.application.config;

import cn.tolim.brainid.application.persistence.ClientMapper;
import cn.tolim.brainid.application.persistence.ConsentMapper;
import cn.tolim.brainid.application.persistence.MybatisClientRepository;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = ClientMapper.class)
public class ClientConfiguration {

    @Bean
    public ClientRepository clientRepository(ClientMapper clients, ConsentMapper consents) {
        return new MybatisClientRepository(clients, consents);
    }

    @Bean
    public ClientRegistry clientRegistry(ClientRepository clientRepository, CryptoFacade cryptoFacade) {
        return new ClientRegistry(clientRepository, cryptoFacade);
    }
}