package cn.tolim.brainid.protocol.saml2;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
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
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.service.SamlClientDirectory;
import cn.tolim.brainid.protocol.saml2.service.SamlIdpInitiatedLogoutService;
import cn.tolim.brainid.protocol.saml2.service.SamlLogoutService;
import cn.tolim.brainid.protocol.saml2.service.SamlRequestSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.service.SamlSsoService;
import cn.tolim.brainid.protocol.saml2.service.StoredSamlClientDirectory;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class SamlTestConfiguration {

    public static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    public static final String BASE_URL = "https://idp.example.com";
    public static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    public static final String ACS_URL = "https://sp.example.com/acs";
    public static final String SP_SLO_URL = "https://sp.example.com/slo";
    public static final String SIGNED_SP_ENTITY_ID = "https://signed-sp.example.com/metadata";
    public static final String SIGNED_ACS_URL = "https://signed-sp.example.com/acs";
    public static final String SIGNED_SP_SLO_URL = "https://signed-sp.example.com/slo";
    public static final String NO_SLO_SP_ENTITY_ID = "https://no-slo.example.com/metadata";
    public static final String SIGNING_KEY_ID = "saml2-test-idp-signing";
    public static final long CLIENT_ID = 42L;
    public static final long SIGNED_CLIENT_ID = 43L;
    public static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    public record SpKey(String keyId) {
    }

    public static String ssoUrl() {
        return BASE_URL + ApiVersion.path("saml2/sso");
    }

    public static String sloUrl() {
        return BASE_URL + ApiVersion.path("saml2/slo");
    }

    @Bean
    public MutableClock clock() {
        return new MutableClock(NOW);
    }

    @Bean(destroyMethod = "close")
    public CryptoFacade cryptoFacade() {
        return CryptoFacade.create();
    }

    @Bean
    public SamlProperties samlProperties() {
        return new SamlProperties(
                IDP_ENTITY_ID,
                URI.create(BASE_URL),
                null,
                null,
                null,
                SIGNING_KEY_ID,
                URI.create("/login"),
                "satoken",
                Duration.ofMinutes(5),
                Duration.ofMinutes(15),
                Duration.ofMinutes(2),
                false);
    }

    @Bean
    public SpKey spKey(CryptoFacade cryptoFacade) {
        return new SpKey(cryptoFacade.signatures().createRsaKey(2048));
    }

    @Bean
    public InMemoryProtocolClientConfigRepository protocolClientConfigRepository(SpKey spKey) {
        InMemoryProtocolClientConfigRepository repository = new InMemoryProtocolClientConfigRepository();
        repository.register(InMemoryProtocolClientConfigRepository.config(
                CLIENT_ID, SP_ENTITY_ID, ACS_URL, SP_SLO_URL, null, Map.of()));
        repository.register(InMemoryProtocolClientConfigRepository.config(
                SIGNED_CLIENT_ID,
                SIGNED_SP_ENTITY_ID,
                SIGNED_ACS_URL,
                SIGNED_SP_SLO_URL,
                null,
                Map.of(
                        SamlClient.VERIFY_KEY_ID_ATTRIBUTE, spKey.keyId(),
                        SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE, "true")));
        repository.register(InMemoryProtocolClientConfigRepository.config(
                44L, NO_SLO_SP_ENTITY_ID, "https://no-slo.example.com/acs", null, null, Map.of()));
        return repository;
    }

    @Bean
    public InMemorySamlRequestRepository samlRequestRepository() {
        return new InMemorySamlRequestRepository();
    }

    @Bean
    public SamlXmlParser samlXmlParser() {
        return new SamlXmlParser();
    }

    @Bean
    public SamlSigner samlSigner(CryptoFacade cryptoFacade) {
        cryptoFacade.signatures().ensureRsaKey(SIGNING_KEY_ID, 2048);
        return new SamlSigner(cryptoFacade, SIGNING_KEY_ID);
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
    public SpMetadataParser spMetadataParser(SamlXmlParser samlXmlParser) {
        return new SpMetadataParser(samlXmlParser);
    }

    @Bean
    public SamlMetadataService samlMetadataService(SamlProperties properties, CryptoFacade cryptoFacade) {
        return new SamlMetadataService(properties, cryptoFacade);
    }

    @Bean
    public SamlClientDirectory samlClientDirectory(
            InMemoryProtocolClientConfigRepository repository, SpMetadataParser spMetadataParser) {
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
            SamlClientDirectory directory, SamlProperties properties, MutableClock clock) {
        return new SamlAuthnRequestValidator(directory, properties, clock);
    }

    @Bean
    public SamlRequestStore samlRequestStore(
            SamlRequestRepository repository, SamlProperties properties, MutableClock clock) {
        return new SamlRequestStore(repository, properties, clock);
    }

    @Bean
    public SamlResponseBuilder samlResponseBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, MutableClock clock) {
        return new SamlResponseBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlLogoutResponseBuilder samlLogoutResponseBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, MutableClock clock) {
        return new SamlLogoutResponseBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlLogoutRequestBuilder samlLogoutRequestBuilder(
            SamlProperties properties, CryptoFacade cryptoFacade, SamlSigner samlSigner, MutableClock clock) {
        return new SamlLogoutRequestBuilder(properties, cryptoFacade, samlSigner, clock);
    }

    @Bean
    public SamlStatusResponse samlStatusResponse(
            SamlProperties properties, CryptoFacade cryptoFacade, MutableClock clock) {
        return new SamlStatusResponse(properties, cryptoFacade, clock);
    }

    @Bean
    public FakeSamlSubjectResolver samlSubjectResolver() {
        return new FakeSamlSubjectResolver();
    }

    @Bean
    public FakeSamlSessionTerminator samlSessionTerminator() {
        return new FakeSamlSessionTerminator();
    }

    @Bean
    public SamlSsoService samlSsoService(
            SamlProperties properties,
            SamlAuthnRequestParser parser,
            SamlAuthnRequestValidator validator,
            SamlClientDirectory directory,
            SamlRequestStore requests,
            FakeSamlSubjectResolver subjectResolver,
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
            FakeSamlSessionTerminator sessionTerminator,
            SamlLogoutResponseBuilder responseBuilder,
            SamlRequestStore requests,
            MutableClock clock) {
        return new SamlLogoutService(
                properties, directory, requestParser, responseParser, signatureVerifier, sessionTerminator,
                responseBuilder, requests, clock);
    }

    @Bean
    public SamlIdpInitiatedLogoutService samlIdpInitiatedLogoutService(
            SamlClientDirectory directory,
            FakeSamlSubjectResolver subjectResolver,
            SamlRequestStore requests,
            SamlLogoutRequestBuilder requestBuilder,
            FakeSamlSessionTerminator sessionTerminator) {
        return new SamlIdpInitiatedLogoutService(
                directory, subjectResolver, requests, requestBuilder, sessionTerminator);
    }
}