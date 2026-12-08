package cn.tolim.brainid.protocol.saml2.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.FakeSamlSubjectResolver;
import cn.tolim.brainid.protocol.saml2.InMemoryProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.InMemorySamlRequestRepository;
import cn.tolim.brainid.protocol.saml2.MutableClock;
import cn.tolim.brainid.protocol.saml2.SamlTestRequests;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestValidator;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.w3c.dom.Document;

class SamlSsoServiceTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String BASE_URL = "https://idp.example.com";
    private static final String SSO_PATH = "/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/sso";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SLO_URL = "https://sp.example.com/slo";
    private static final String SIGNED_SP_ENTITY_ID = "https://signed-sp.example.com/metadata";
    private static final String SIGNED_ACS_URL = "https://signed-sp.example.com/acs";
    private static final String IDP_KEY_ID = "saml2-sso-test-idp";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final ProtocolSubject ALICE = new ProtocolSubject(7L, "acme", "alice", "Alice Doe");

    private final MutableClock clock = new MutableClock(NOW);
    private final FakeSamlSubjectResolver subjectResolver = new FakeSamlSubjectResolver();
    private final InMemorySamlRequestRepository repository = new InMemorySamlRequestRepository();

    private CryptoFacade crypto;
    private String spKeyId;
    private SamlSsoService service;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(IDP_KEY_ID, 2048);
        spKeyId = crypto.signatures().createRsaKey(2048);

        InMemoryProtocolClientConfigRepository configs = new InMemoryProtocolClientConfigRepository();
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, SP_ENTITY_ID, ACS_URL, SLO_URL, null, Map.of()));
        configs.register(InMemoryProtocolClientConfigRepository.config(
                43L,
                SIGNED_SP_ENTITY_ID,
                SIGNED_ACS_URL,
                SLO_URL,
                null,
                Map.of(
                        SamlClient.VERIFY_KEY_ID_ATTRIBUTE, spKeyId,
                        SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE, "true")));

        SamlXmlParser parser = new SamlXmlParser();
        SamlProperties properties = properties(false);
        StoredSamlClientDirectory directory = new StoredSamlClientDirectory(configs, new SpMetadataParser(parser));
        service = new SamlSsoService(
                properties,
                new SamlAuthnRequestParser(parser),
                new SamlAuthnRequestValidator(directory, properties, clock),
                directory,
                new SamlRequestStore(repository, properties, clock),
                subjectResolver,
                new SamlRequestSignatureVerifier(crypto, new SamlSignatureVerifier(crypto)),
                new SamlResponseBuilder(properties, crypto, new SamlSigner(crypto, IDP_KEY_ID), clock));
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void redirectsToTheLoginPageWhenNoSessionExists() {
        SamlResult result = service.sso(redirectInput(request("_request-1")));

        assertThat(result).isInstanceOf(SamlResult.Redirect.class);
        URI location = ((SamlResult.Redirect) result).location();
        assertThat(location.toString())
                .startsWith("/login?returnUrl=")
                .contains("requestId%3D_request-1");
        assertThat(repository.size()).isEqualTo(1);
    }

    @Test
    void issuesAnAssertionForTheConfirmedRequestAfterLogin() {
        service.sso(redirectInput(request("_request-2")));
        subjectResolver.setSubject(ALICE);

        SamlResult result = service.sso(confirmInput("_request-2"));

        assertThat(result).isInstanceOf(SamlResult.PostForm.class);
        assertThat(((SamlResult.PostForm) result).html())
                .contains("action=\"" + ACS_URL + "\"")
                .contains("name=\"SAMLResponse\"")
                .contains("name=\"RelayState\" value=\"relay-_request-2\"");
    }

    @Test
    void rejectsAConfirmedRequestThatWasAlreadyUsed() {
        service.sso(redirectInput(request("_request-3")));
        subjectResolver.setSubject(ALICE);
        service.sso(confirmInput("_request-3"));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(confirmInput("_request-3")))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_REPLAYED));
    }

    @Test
    void rejectsAnUnknownConfirmedRequest() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(confirmInput("_unknown")))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_UNKNOWN));
    }

    @Test
    void rejectsAConfirmedRequestThatExpired() {
        service.sso(redirectInput(request("_request-4")));
        clock.advance(Duration.ofMinutes(16));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(confirmInput("_request-4")))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_EXPIRED));
    }

    @Test
    void requiresASignedRequestWhenTheServiceProviderDemandsOne() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(redirectInput(
                        request("_request-5", SIGNED_SP_ENTITY_ID, SIGNED_ACS_URL))))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_REQUIRED));
    }

    @Test
    void requiresASignedRequestWhenTheIdpIsConfiguredForIt() {
        SamlSsoService strict = strictService();
        AuthnRequest request = request("_request-6");

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> strict.sso(redirectInput(request)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_REQUIRED));
    }

    @Test
    void acceptsARequestSignatureOverTheRedirectBinding() {
        String samlRequest = SamlTestRequests.redirect(SamlTestRequests.document(
                request("_request-7", SIGNED_SP_ENTITY_ID, SIGNED_ACS_URL)));
        SamlTestRequests.SignedRedirect signed =
                SamlTestRequests.signedRedirect(samlRequest, "relay-signed", crypto, spKeyId);

        SamlResult result = service.sso(new SamlSsoInput(
                SamlBinding.HTTP_REDIRECT,
                signed.samlRequest(),
                signed.relayState(),
                signed.signature(),
                signed.sigAlg(),
                null,
                signed.rawQuery()));

        assertThat(result).isInstanceOf(SamlResult.Redirect.class);
    }

    @Test
    void rejectsARequestSignatureThatDoesNotMatch() {
        String samlRequest = SamlTestRequests.redirect(SamlTestRequests.document(
                request("_request-8", SIGNED_SP_ENTITY_ID, SIGNED_ACS_URL)));
        SamlTestRequests.SignedRedirect signed =
                SamlTestRequests.signedRedirect(samlRequest, "relay-signed", crypto, spKeyId);
        SamlTestRequests.SignedRedirect tampered =
                SamlTestRequests.signedRedirect(samlRequest, "relay-other", crypto, spKeyId);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(new SamlSsoInput(
                        SamlBinding.HTTP_REDIRECT,
                        signed.samlRequest(),
                        signed.relayState(),
                        tampered.signature(),
                        signed.sigAlg(),
                        null,
                        signed.rawQuery())))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_INVALID));
    }

    @Test
    void acceptsARequestThatCarriesAnXmlSignature() {
        Document document = SamlTestRequests.sign(
                SamlTestRequests.document(request("_request-9", SIGNED_SP_ENTITY_ID, SIGNED_ACS_URL)),
                crypto,
                spKeyId);
        subjectResolver.setSubject(ALICE);

        SamlResult result = service.sso(new SamlSsoInput(
                SamlBinding.HTTP_POST, SamlTestRequests.post(document), "relay-signed", null, null, null, null));

        assertThat(result).isInstanceOf(SamlResult.PostForm.class);
        assertThat(((SamlResult.PostForm) result).html())
                .contains("action=\"" + SIGNED_ACS_URL + "\"");
    }

    @Test
    void rejectsAnOversizedRelayState() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(new SamlSsoInput(
                        SamlBinding.HTTP_POST,
                        SamlTestRequests.post(SamlTestRequests.document(request("_request-10"))),
                        "s".repeat(81),
                        null,
                        null,
                        null,
                        null)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.RELAY_STATE_INVALID));
    }

    @Test
    void rejectsAnUnknownServiceProvider() {
        AuthnRequest unknown = SamlTestRequests.authnRequest("_request-11", "https://unknown.example.com", NOW);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.sso(redirectInput(unknown)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_UNKNOWN));
    }

    private SamlSsoService strictService() {
        InMemoryProtocolClientConfigRepository configs = new InMemoryProtocolClientConfigRepository();
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, SP_ENTITY_ID, ACS_URL, SLO_URL, null, Map.of()));
        SamlXmlParser parser = new SamlXmlParser();
        SamlProperties properties = properties(true);
        StoredSamlClientDirectory directory = new StoredSamlClientDirectory(configs, new SpMetadataParser(parser));
        return new SamlSsoService(
                properties,
                new SamlAuthnRequestParser(parser),
                new SamlAuthnRequestValidator(directory, properties, clock),
                directory,
                new SamlRequestStore(repository, properties, clock),
                subjectResolver,
                new SamlRequestSignatureVerifier(crypto, new SamlSignatureVerifier(crypto)),
                new SamlResponseBuilder(properties, crypto, new SamlSigner(crypto, IDP_KEY_ID), clock));
    }

    private static SamlSsoInput confirmInput(String requestId) {
        return new SamlSsoInput(SamlBinding.HTTP_REDIRECT, null, null, null, null, requestId, null);
    }

    private static SamlSsoInput redirectInput(AuthnRequest request) {
        return new SamlSsoInput(
                SamlBinding.HTTP_REDIRECT,
                SamlTestRequests.redirect(SamlTestRequests.document(request)),
                "relay-" + request.getID(),
                null,
                null,
                null,
                null);
    }

    private static AuthnRequest request(String id) {
        return request(id, SP_ENTITY_ID, ACS_URL);
    }

    private static AuthnRequest request(String id, String entityId, String acsUrl) {
        AuthnRequest request = SamlTestRequests.authnRequest(id, entityId, NOW);
        request.setAssertionConsumerServiceURL(acsUrl);
        request.setDestination(BASE_URL + SSO_PATH);
        return request;
    }

    private static SamlProperties properties(boolean requireSignedAuthnRequest) {
        return new SamlProperties(
                IDP_ENTITY_ID,
                URI.create(BASE_URL),
                null,
                null,
                null,
                IDP_KEY_ID,
                URI.create("/login"),
                "satoken",
                Duration.ofMinutes(5),
                Duration.ofMinutes(15),
                Duration.ofMinutes(2),
                requireSignedAuthnRequest);
    }
}