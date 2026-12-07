package cn.tolim.brainid.communal.protocol.saml20.autoconfigure;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.metadata.entity.Saml20Metadata;
import cn.tolim.brainid.communal.protocol.saml20.provider.AuthnResponseGenerator;
import cn.tolim.brainid.communal.protocol.saml20.provider.SamlBindingAdapterFactory;
import cn.tolim.brainid.communal.protocol.saml20.saml.EndpointGenerator;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.xml.impl.BasicParserPool;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;
import org.opensaml.storage.impl.MemoryStorageService;
import org.opensaml.storage.impl.StorageServiceReplayCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

import java.time.Duration;

@AutoConfiguration
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
@ComponentScan(basePackages = {
        "cn.tolim.brainid.communal.protocol.saml20.provider",
        "cn.tolim.brainid.communal.protocol.saml20.metadata",
})
public class Saml20AutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(Saml20AutoConfiguration.class);

    @Bean(name = "samlBootstrapInitializer")
    String samlBootstrapInitializer() {
        SamlBootstrap.initialize();
        return "";
    }

    @Bean(name = "timeService")
    TimeService TimeService() {
        TimeService timeService = new TimeService();
        return timeService;
    }

    @Bean(name = "idService")
    IDService idService() {
        IDService idService = new IDService();
        return idService;
    }

    @Bean(name = "endpointGenerator")
    EndpointGenerator endpointGenerator() {
        EndpointGenerator generator = new EndpointGenerator();
        return generator;
    }

    @Bean(name = "authnResponseGenerator")
    AuthnResponseGenerator authnResponseGenerator(TimeService timeService, IDService idService,
                                                  ActionService actionService,
                                                  @Value("${brainid.saml.v20.idp.issuer}") String issuerEntityName) {
        _logger.debug("issuerEntityName {}", issuerEntityName);
        AuthnResponseGenerator generator = new AuthnResponseGenerator(
                issuerEntityName, timeService, idService, actionService);
        return generator;
    }

    @Bean(name = "issuerEntityName")
    String issuerEntityName(
            @Value("${brainid.saml.v20.idp.issuer}") String issuerEntityName) {
        return issuerEntityName;
    }

    @Bean(name = "saml20Metadata")
    Saml20Metadata saml20Metadata(
            @Value("${brainid.saml.v20.metadata.orgName}") String orgName,
            @Value("${brainid.saml.v20.metadata.orgDisplayName}") String orgDisplayName,
            @Value("${brainid.saml.v20.metadata.orgURL}") String orgURL,
            @Value("${brainid.saml.v20.metadata.company}") String company,
            @Value("${brainid.saml.v20.metadata.contactType}") String contactType,
            @Value("${brainid.saml.v20.metadata.givenName}") String givenName,
            @Value("${brainid.saml.v20.metadata.surName}") String surName,
            @Value("${brainid.saml.v20.metadata.emailAddress}") String emailAddress,
            @Value("${brainid.saml.v20.metadata.telephoneNumber}") String telephoneNumber) {
        Saml20Metadata metadata = new Saml20Metadata();
        metadata.setOrgName(orgName);
        metadata.setOrgDisplayName(orgDisplayName);
        metadata.setOrgURL(orgURL);
        metadata.setCompany(company);
        metadata.setContactType(contactType);
        metadata.setGivenName(givenName);
        metadata.setSurName(surName);
        metadata.setEmailAddress(emailAddress);
        metadata.setTelephoneNumber(telephoneNumber);
        return metadata;
    }

    @Bean(name = "samlMemoryStorageService")
    MemoryStorageService samlMemoryStorageService() throws ComponentInitializationException {
        MemoryStorageService memoryStorageService = new MemoryStorageService();
        memoryStorageService.setId("brainid.saml.replay.storage");
        memoryStorageService.initialize();
        return memoryStorageService;
    }

    @Bean(name = "replayCache")
    StorageServiceReplayCache replayCache(MemoryStorageService samlMemoryStorageService)
            throws ComponentInitializationException {
        StorageServiceReplayCache replayCache = new StorageServiceReplayCache();
        replayCache.setId("brainid.saml.replay.cache");
        replayCache.setStorage(samlMemoryStorageService);
        replayCache.initialize();
        return replayCache;
    }

    @Bean(name = "messageReplaySecurityHandler")
    MessageReplaySecurityHandler messageReplaySecurityHandler(
            StorageServiceReplayCache replayCache,
            @Value("${brainid.saml.v20.replay.cache.life.in.millis}") long duration)
            throws ComponentInitializationException {
        MessageReplaySecurityHandler messageReplaySecurityHandler = new MessageReplaySecurityHandler();
        messageReplaySecurityHandler.setReplayCache(replayCache);
        messageReplaySecurityHandler.setExpires(Duration.ofMillis(duration));
        messageReplaySecurityHandler.setRequiredRule(true);
        messageReplaySecurityHandler.initialize();
        return messageReplaySecurityHandler;
    }

    @Bean(name = "samlParserPool")
    BasicParserPool samlParserPool(
            @Value("${brainid.saml.v20.max.parser.pool.size}") int maxPoolSize)
            throws ComponentInitializationException {
        SamlBootstrap.initialize();
        BasicParserPool samlParserPool = new BasicParserPool();
        samlParserPool.setMaxPoolSize(maxPoolSize);
        samlParserPool.initialize();
        XMLObjectProviderRegistrySupport.setParserPool(samlParserPool);
        return samlParserPool;
    }

    @Bean(name = "messageLifetimeSecurityHandler")
    MessageLifetimeSecurityHandler messageLifetimeSecurityHandler(
            @Value("${brainid.saml.v20.issue.instant.check.clock.skew.in.seconds}") int newClockSkew,
            @Value("${brainid.saml.v20.issue.instant.check.validity.time.in.seconds}") int newExpires)
            throws ComponentInitializationException {
        MessageLifetimeSecurityHandler messageLifetimeSecurityHandler =
                new MessageLifetimeSecurityHandler();
        messageLifetimeSecurityHandler.setClockSkew(Duration.ofSeconds(newClockSkew));
        messageLifetimeSecurityHandler.setMessageLifetime(Duration.ofSeconds(newExpires));
        messageLifetimeSecurityHandler.setRequiredRule(true);
        messageLifetimeSecurityHandler.initialize();
        return messageLifetimeSecurityHandler;
    }

    @Bean
    SamlBindingAdapterFactory samlBindingAdapterFactory(
            BasicParserPool samlParserPool,
            @Qualifier("keyStoreLoader") KeyStoreLoader keyStoreLoader,
            MessageLifetimeSecurityHandler messageLifetimeSecurityHandler,
            MessageReplaySecurityHandler messageReplaySecurityHandler,
            @Value("${brainid.saml.v20.idp.issuer}") String issuerEntityName) {
        return new SamlBindingAdapterFactory(
                samlParserPool,
                keyStoreLoader,
                messageLifetimeSecurityHandler,
                messageReplaySecurityHandler,
                issuerEntityName);
    }

}