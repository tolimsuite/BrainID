package cn.tolim.brainid.communal.protocol.saml20.autoconfigure;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.metadata.entity.Saml20Metadata;
import cn.tolim.brainid.communal.protocol.saml20.binding.PostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractPostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPPostDecoder;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPRedirectDecoder;
import cn.tolim.brainid.communal.protocol.saml20.provider.AuthnResponseGenerator;
import cn.tolim.brainid.communal.protocol.saml20.provider.SamlBindingAdapterFactory;
import cn.tolim.brainid.communal.protocol.saml20.saml.EndpointGenerator;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import cn.tolim.brainid.communal.protocol.saml20.xml.SAML2ValidatorSuite;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;
import org.opensaml.util.storage.MapBasedStorageService;
import org.opensaml.util.storage.ReplayCache;
import org.opensaml.util.storage.ReplayCacheEntry;
import org.opensaml.xml.ConfigurationException;
import org.opensaml.xml.parse.BasicParserPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

@AutoConfiguration
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
@ComponentScan(basePackages = {
        "cn.tolim.brainid.communal.protocol.saml20.provider",
        "cn.tolim.brainid.communal.protocol.saml20.metadata",
})
public class Saml20AutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(Saml20AutoConfiguration.class);

    @Bean(name = "samlBootstrapInitializer")
    String samlBootstrapInitializer() throws ConfigurationException {
        org.opensaml.DefaultBootstrap.bootstrap();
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

    @Bean(name = "samlValidaotrSuite")
    SAML2ValidatorSuite validatorSuite() {
        SAML2ValidatorSuite validatorSuite = new SAML2ValidatorSuite();
        return validatorSuite;
    }

    @SuppressWarnings("rawtypes")
    @Bean(name = "mapBasedStorageService")
    MapBasedStorageService mapBasedStorageService() {
        MapBasedStorageService mapBasedStorageService = new MapBasedStorageService();
        return mapBasedStorageService;
    }

    @Bean(name = "replayCache")
    ReplayCache replayCache(MapBasedStorageService<String, ReplayCacheEntry> mapBasedStorageService,
                            @Value("${brainid.saml.v20.replay.cache.life.in.millis}") long duration) {
        ReplayCache replayCache = new ReplayCache(mapBasedStorageService, duration);
        return replayCache;
    }

    @Bean(name = "messageReplayRule")
    MessageReplayRule messageReplayRule(ReplayCache replayCache) {
        MessageReplayRule messageReplayRule = new MessageReplayRule(replayCache);
        return messageReplayRule;
    }

    @Bean(name = "samlParserPool")
    BasicParserPool samlParserPool(
            @Value("${brainid.saml.v20.max.parser.pool.size}") int maxPoolSize) {
        BasicParserPool samlParserPool = new BasicParserPool();
        samlParserPool.setMaxPoolSize(maxPoolSize);
        return samlParserPool;
    }

    @Bean(name = "issueInstantRule")
    IssueInstantRule issueInstantRule(
            @Value("${brainid.saml.v20.issue.instant.check.clock.skew.in.seconds}") int newClockSkew,
            @Value("${brainid.saml.v20.issue.instant.check.validity.time.in.seconds}") int newExpires) {
        IssueInstantRule decoder = new IssueInstantRule(newClockSkew, newExpires);
        decoder.setRequiredRule(true);
        return decoder;
    }

    @Bean(name = "openHTTPPostDecoder")
    OpenHTTPPostDecoder openHTTPPostDecoder(BasicParserPool samlParserPool,
                                            @Value("${brainid.saml.v20.idp.receiver.endpoint}") String receiverEndpoint) {
        OpenHTTPPostDecoder decoder = new OpenHTTPPostDecoder(samlParserPool);
        decoder.setReceiverEndpoint(receiverEndpoint);
        return decoder;
    }

    @Bean(name = "openHTTPRedirectDecoder")
    OpenHTTPRedirectDecoder openHTTPRedirectDecoder(BasicParserPool samlParserPool,
                                                    @Value("${brainid.saml.v20.idp.receiver.endpoint}") String receiverEndpoint) {
        OpenHTTPRedirectDecoder decoder = new OpenHTTPRedirectDecoder(samlParserPool);
        decoder.setReceiverEndpoint(receiverEndpoint);
        return decoder;
    }

    @Bean
    SamlBindingAdapterFactory samlBindingAdapterFactory(
            OpenHTTPPostDecoder openHTTPPostDecoder,
            OpenHTTPRedirectDecoder openHTTPRedirectDecoder,
            @Qualifier("keyStoreLoader") KeyStoreLoader keyStoreLoader,
            IssueInstantRule issueInstantRule,
            MessageReplayRule messageReplayRule,
            @Value("${brainid.saml.v20.idp.issuer}") String issuerEntityName) {
        return new SamlBindingAdapterFactory(
                openHTTPPostDecoder,
                openHTTPRedirectDecoder,
                keyStoreLoader,
                issueInstantRule,
                messageReplayRule,
                issuerEntityName);
    }

}
