package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.core.id.SnowFlakeId;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.core.id.generator.SnowFlakeIdGenerator;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.crypto.password.Pbkdf2PasswordEncoder;
import cn.tolim.brainid.communal.crypto.password.SM3PasswordEncoder;
import cn.tolim.brainid.communal.crypto.password.StandardPasswordEncoder;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.datasource.cache.impl.InMemoryMomentaryService;
import cn.tolim.brainid.communal.datasource.cache.impl.RedisMomentaryService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@AutoConfiguration
public class ApplicationAutoConfiguration {
    static final Logger _logger = LoggerFactory.getLogger(ApplicationAutoConfiguration.class);

    @Bean
    PasswordReciprocal passwordReciprocal(AuthJwkConfig authJwkConfig,
                                          @Value("${brainid.crypto.reciprocal:}") String reciprocalKey) {
        authJwkConfig.checkProductionEnvironmentSecret();
        PasswordReciprocal.requireConfiguredKey(reciprocalKey);
        if (StringUtils.length(reciprocalKey) < 22) {
            _logger.warn("Production Environment [brainid.crypto.reciprocal] The reciprocal key is default or length is less than 22, it will be a security risk.");
        }
        PasswordReciprocal.setReciprocalKey(reciprocalKey);
        _logger.debug("init PasswordReciprocal .");
        return PasswordReciprocal.getInstance();
    }

    @Bean
    DataSourceTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    PasswordEncoder passwordEncoder(
            @Value("${brainid.crypto.password.encoder:pbkdf2}") String idForEncode) {
        Map<String, PasswordEncoder> encoders = new HashMap<>();
        encoders.put("pbkdf2", new Pbkdf2PasswordEncoder());
        encoders.put("sm3", new SM3PasswordEncoder());
        encoders.put("sha256", new StandardPasswordEncoder());
        encoders.put("sha384", new StandardPasswordEncoder("SHA-384", ""));
        encoders.put("sha512", new StandardPasswordEncoder("SHA-512", ""));

        PasswordEncoder passwordEncoder =
                new DelegatingPasswordEncoder(idForEncode, encoders);

        if (_logger.isTraceEnabled()) {
            _logger.trace("Password Encoders :");
            for (Map.Entry<String, PasswordEncoder> entry : encoders.entrySet()) {
                _logger.trace("{}= {}", String.format("%-10s", entry.getKey()), entry.getValue().getClass().getName());
            }
        }
        _logger.debug("{} is default encoder", idForEncode);
        return passwordEncoder;
    }


    @Bean
    @ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
    KeyStoreLoader keyStoreLoader(
            @Value("${brainid.saml.v20.idp.issuing.entity.id}") String entityName,
            @Value("${brainid.saml.v20.idp.keystore.password}") String keystorePassword,
            @Value("${brainid.saml.v20.idp.keystore}") Resource keystoreFile,
            @Value("${brainid.saml.v20.idp.keystore.type:JKS}") String keystoreType,
            @Value("${brainid.saml.v20.idp.keystore.alias:brainid}") String keystoreAlias) {
        KeyStoreLoader keyStoreLoader = new KeyStoreLoader();
        keyStoreLoader.setEntityName(entityName);
        keyStoreLoader.setKeystorePassword(keystorePassword);
        keyStoreLoader.setKeystoreFile(keystoreFile);
        keyStoreLoader.setKeystoreType(keystoreType);
        keyStoreLoader.setAlias(keystoreAlias);
        return keyStoreLoader;
    }

    @Bean
    IdGeneratorFactory idGeneratorFactory(
            @Value("${brainid.id.strategy:SnowFlake}") String strategy,
            @Value("${brainid.id.datacenterId:0}") int datacenterId,
            @Value("${brainid.id.machineId:0}") int machineId) {
        IdGeneratorFactory idGeneratorFactory = new IdGeneratorFactory(strategy);
        SnowFlakeId snowFlakeId = new SnowFlakeId(datacenterId, machineId);
        IdGeneratorFactory.register(strategy, new SnowFlakeIdGenerator(snowFlakeId));
        WebContext.setIdGeneratorFactory(idGeneratorFactory);
        return idGeneratorFactory;
    }


    @Bean
    MomentaryService momentaryService(
            RedisConnectionFactory redisConnFactory,
            @Value("${brainid.server.persistence}") int persistence) {
        MomentaryService momentaryService;
        if (persistence == ConstsPersistence.REDIS) {
            momentaryService = new RedisMomentaryService(redisConnFactory);
        } else {
            momentaryService = new InMemoryMomentaryService();
        }
        return momentaryService;
    }

}
