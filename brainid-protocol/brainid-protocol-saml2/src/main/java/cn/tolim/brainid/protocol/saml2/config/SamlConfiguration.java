package cn.tolim.brainid.protocol.saml2.config;

import java.time.Clock;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
import cn.tolim.brainid.protocol.saml2.persistence.MybatisSamlRequestRepository;
import cn.tolim.brainid.protocol.saml2.persistence.SamlRequestMapper;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestValidator;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutResponseParser;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestRepository;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutRequestBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlStatusResponse;
import cn.tolim.brainid.protocol.saml2.service.SamlClientDirectory;
import cn.tolim.brainid.protocol.saml2.service.SamlIdpInitiatedLogoutService;
import cn.tolim.brainid.protocol.saml2.service.SamlLogoutService;
import cn.tolim.brainid.protocol.saml2.service.SamlRequestSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.service.SamlSessionTerminator;
import cn.tolim.brainid.protocol.saml2.service.SamlSsoService;
import cn.tolim.brainid.protocol.saml2.service.SamlSubjectResolver;
import cn.tolim.brainid.protocol.saml2.service.StoredSamlClientDirectory;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import cn.tolim.brainid.protocol.saml2.subject.SaTokenSamlSessionTerminator;
import cn.tolim.brainid.protocol.saml2.subject.SaTokenSamlSubjectResolver;
import cn.tolim.brainid.core.session.login.LoginSessions;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import(SamlWebConfiguration.class)
@EnableConfigurationProperties(SamlProperties.class)
@MapperScan(basePackageClasses = SamlRequestMapper.class)
public class SamlConfiguration {

    private static final int SIGNING_KEY_BITS = 2048;

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean(SamlSubjectResolver.class)
    public SamlSubjectResolver samlSubjectResolver(LoginSessions sessions, SamlProperties properties) {
        return new SaTokenSamlSubjectResolver(sessions, properties.tokenName());
    }

    @Bean
    @ConditionalOnMissingBean(SamlSessionTerminator.class)
    public SamlSessionTerminator samlSessionTerminator(LoginSessions sessions) {
        return new SaTokenSamlSessionTerminator(sessions);
    }

    @Bean
    public SamlSigner samlSigner(CryptoFacade cryptoFacade, SamlProperties properties) {
        cryptoFacade.signatures().ensureRsaKey(properties.signingKeyId(), SIGNING_KEY_BITS);
        return new SamlSigner(cryptoFacade, properties.signingKeyId());
    }

    @Bean
    public SamlSignatureVerifier samlSignatureVerifier(CryptoFacade cryptoFacade) {
        return new SamlSignatureVerifier(cryptoFacade);
    }

    @Bean
    public SamlRequestSignatureVerifier samlRequestSignatureVerifier(
            CryptoFacade cryptoFacade, SamlSignatureVerifier samlSignatureVerifier) {
        return new SamlRequestSignatureVerifier(cryptoFacade, samlSignatureVerifier);
    }

    @Bean
    public SamlXmlParser samlXmlParser() {
        return new SamlXmlParser();
    }

    @Bean
    public SpMetadataParser spMetadataParser(SamlXmlParser samlXmlParser) {
        return new SpMetadataParser(samlXmlParser);
    }

    @Bean
    public SamlMetadataService samlMetadataService(SamlProperties properties, CryptoFacade cryptoFacade) {
        return new SamlMetadataService(properties, cryptoFacade);
    }

    @Bean
    public SamlClientDirectory samlClientDirectory(
            ProtocolClientConfigRepository repository, SpMetadataParser spMetadataParser) {
        return new StoredSamlClientDirectory(repository, spMetadataParser);
    }

    @Bean
    public SamlAuthnRequestParser samlAuthnRequestParser(SamlXmlParser samlXmlParser) {
        return new SamlAuthnRequestParser(samlXmlParser);
    }

    @Bean
    public SamlLogoutRequestParser samlLogoutRequestParser(SamlXmlParser samlXmlParser) {
        return new SamlLogoutRequestParser(samlXmlParser);
    }

    @Bean
    public SamlLogoutResponseParser samlLogoutResponseParser(SamlXmlParser samlXmlParser) {
        return new SamlLogoutResponseParser(samlXmlParser);
    }

    @Bean
    public SamlAuthnRequestValidator samlAuthnRequestValidator(
            SamlClientDirectory directory, SamlProperties properties, Clock clock) {
        return new SamlAuthnRequestValidator(directory, properties, clock);
    }

    @Bean
    public SamlRequestRepository samlRequestRepository(SamlRequestMapper mapper) {
        return new MybatisSamlRequestRepository(mapper);
    }

    @Bean
    public SamlRequestStore samlRequestStore(
            SamlRequestRepository repository, SamlProperties properties, Clock clock) {
        return new SamlRequestStore(repository, properties, clock);
    }

    @Bean
    public SamlResponseBuilder samlResponseBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, Clock clock) {
        return new SamlResponseBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlLogoutResponseBuilder samlLogoutResponseBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, Clock clock) {
        return new SamlLogoutResponseBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlLogoutRequestBuilder samlLogoutRequestBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, Clock clock) {
        return new SamlLogoutRequestBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlStatusResponse samlStatusResponse(
            SamlProperties properties, CryptoFacade cryptoFacade, Clock clock) {
        return new SamlStatusResponse(properties, cryptoFacade, clock);
    }

    @Bean
    public SamlSsoService samlSsoService(
            SamlProperties properties,
            SamlAuthnRequestParser parser,
            SamlAuthnRequestValidator validator,
            SamlClientDirectory directory,
            SamlRequestStore requests,
            SamlSubjectResolver subjectResolver,
            SamlRequestSignatureVerifier signatureVerifier,
            SamlResponseBuilder responseBuilder) {
        return new SamlSsoService(
                properties, parser, validator, directory, requests, subjectResolver, signatureVerifier, responseBuilder);
    }

    @Bean
    public SamlLogoutService samlLogoutService(
            SamlProperties properties,
            SamlClientDirectory directory,
            SamlLogoutRequestParser requestParser,
            SamlLogoutResponseParser responseParser,
            SamlRequestSignatureVerifier signatureVerifier,
            SamlSessionTerminator sessionTerminator,
            SamlLogoutResponseBuilder responseBuilder,
            SamlRequestStore requests,
            Clock clock) {
        return new SamlLogoutService(
                properties, directory, requestParser, responseParser, signatureVerifier, sessionTerminator,
                responseBuilder, requests, clock);
    }

    @Bean
    public SamlIdpInitiatedLogoutService samlIdpInitiatedLogoutService(
            SamlClientDirectory directory,
            SamlSubjectResolver subjectResolver,
            SamlRequestStore requests,
            SamlLogoutRequestBuilder requestBuilder,
            SamlSessionTerminator sessionTerminator) {
        return new SamlIdpInitiatedLogoutService(
                directory, subjectResolver, requests, requestBuilder, sessionTerminator);
    }
}