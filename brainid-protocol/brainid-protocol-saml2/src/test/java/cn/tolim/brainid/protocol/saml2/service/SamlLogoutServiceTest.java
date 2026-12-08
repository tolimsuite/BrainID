package cn.tolim.brainid.protocol.saml2.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.FakeSamlSessionTerminator;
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
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutResponseParser;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.w3c.dom.Document;

class SamlLogoutServiceTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String BASE_URL = "https://idp.example.com";
    private static final String SLO_PATH = "/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/slo";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SP_SLO_URL = "https://sp.example.com/slo";
    private static final String SIGNED_SP_ENTITY_ID = "https://signed-sp.example.com/metadata";
    private static final String OTHER_SP_ENTITY_ID = "https://other-sp.example.com/metadata";
    private static final String IDP_KEY_ID = "saml2-logout-test-idp";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final MutableClock clock = new MutableClock(NOW);
    private final FakeSamlSessionTerminator terminator = new FakeSamlSessionTerminator();
    private final InMemorySamlRequestRepository repository = new InMemorySamlRequestRepository();

    private CryptoFacade crypto;
    private SamlRequestStore requests;
    private SamlLogoutService service;
    private SamlClient client;
    private SamlClient signedClient;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(IDP_KEY_ID, 2048);
        String spKeyId = crypto.signatures().createRsaKey(2048);

        InMemoryProtocolClientConfigRepository configs = new InMemoryProtocolClientConfigRepository();
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, SP_ENTITY_ID, ACS_URL, SP_SLO_URL, null, Map.of()));
        configs.register(InMemoryProtocolClientConfigRepository.config(
                43L,
                SIGNED_SP_ENTITY_ID,
                ACS_URL,
                SP_SLO_URL,
                null,
                Map.of(SamlClient.VERIFY_KEY_ID_ATTRIBUTE, spKeyId, SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE, "true")));
        configs.register(InMemoryProtocolClientConfigRepository.config(
                44L, OTHER_SP_ENTITY_ID, ACS_URL, SP_SLO_URL, null, Map.of()));

        SamlXmlParser parser = new SamlXmlParser();
        SamlProperties properties = properties();
        StoredSamlClientDirectory directory = new StoredSamlClientDirectory(configs, new SpMetadataParser(parser));
        client = directory.findByEntityId(SP_ENTITY_ID).orElseThrow();
        signedClient = directory.findByEntityId(SIGNED_SP_ENTITY_ID).orElseThrow();
        requests = new SamlRequestStore(repository, properties, clock);
        SamlSigner signer = new SamlSigner(crypto, IDP_KEY_ID);
        service = new SamlLogoutService(
                properties,
                directory,
                new SamlLogoutRequestParser(parser),
                new SamlLogoutResponseParser(parser),
                new SamlRequestSignatureVerifier(crypto, new SamlSignatureVerifier(crypto)),
                terminator,
                new SamlLogoutResponseBuilder(properties, crypto, signer, clock),
                requests,
                clock);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void terminatesTheSessionAndReturnsASignedResponseOverThePostBinding() {
        SamlResult result = service.logout(postInput(logoutRequest("_logout-1", SP_ENTITY_ID), "relay-1"));

        assertThat(terminator.terminations()).isEqualTo(1);
        assertThat(result).isInstanceOf(SamlResult.PostForm.class);
        assertThat(((SamlResult.PostForm) result).html())
                .contains("action=\"" + SP_SLO_URL + "\"")
                .contains("name=\"SAMLResponse\"")
                .contains("name=\"RelayState\" value=\"relay-1\"");
        assertThat(repository.find("_logout-1")).isPresent();
    }

    @Test
    void echoesTheRelayStateOverTheRedirectBinding() {
        SamlResult result = service.logout(redirectInput(logoutRequest("_logout-2", SP_ENTITY_ID), "relay-2"));

        assertThat(result).isInstanceOf(SamlResult.Redirect.class);
        assertThat(((SamlResult.Redirect) result).location().toString())
                .startsWith(SP_SLO_URL + "?SAMLResponse=")
                .endsWith("&RelayState=relay-2");
    }

    @Test
    void rejectsAReplayedLogoutRequest() {
        service.logout(postInput(logoutRequest("_logout-3", SP_ENTITY_ID), null));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(logoutRequest("_logout-3", SP_ENTITY_ID), null)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_REPLAYED));
        assertThat(terminator.terminations()).isEqualTo(1);
    }

    @Test
    void rejectsAnUnknownServiceProviderWithoutTerminatingTheSession() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(
                        logoutRequest("_logout-4", "https://unknown.example.com/metadata"), null)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_UNKNOWN));
        assertThat(terminator.terminations()).isZero();
    }

    @Test
    void rejectsAnExpiredLogoutRequestWithoutTerminatingTheSession() {
        LogoutRequest expired = logoutRequest("_logout-5", SP_ENTITY_ID);
        expired.setNotOnOrAfter(NOW.minus(Duration.ofMinutes(5)));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(expired, null)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_EXPIRED));
        assertThat(terminator.terminations()).isZero();
    }

    @Test
    void rejectsADestinationThatIsNotTheIdpEndpoint() {
        LogoutRequest request = logoutRequest("_logout-6", SP_ENTITY_ID);
        request.setDestination("https://other.example.com/slo");

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(request, null)))
                .withMessageContaining("Destination");
    }

    @Test
    void requiresASignatureWhenTheServiceProviderDemandsOne() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(logoutRequest("_logout-7", SIGNED_SP_ENTITY_ID), null)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_REQUIRED));
        assertThat(terminator.terminations()).isZero();
    }

    @Test
    void rejectsAnOversizedRelayState() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(postInput(logoutRequest("_logout-8", SP_ENTITY_ID), "r".repeat(81))))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.RELAY_STATE_INVALID));
    }

    @Test
    void completesTheIdpInitiatedLogoutWhenTheServiceProviderResponds() {
        requests.registerLogout("_idp-logout-1", client, "relay-9");

        SamlResult result = service.logout(responseInput(logoutResponse("_response-1", SP_ENTITY_ID, "_idp-logout-1")));

        assertThat(result).isInstanceOf(SamlResult.NoContent.class);
        assertThat(repository.find("_idp-logout-1").orElseThrow().consumedAt()).isNotNull();
    }

    @Test
    void rejectsAReplayedLogoutResponse() {
        requests.registerLogout("_idp-logout-2", client, null);
        service.logout(responseInput(logoutResponse("_response-2", SP_ENTITY_ID, "_idp-logout-2")));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(
                        responseInput(logoutResponse("_response-3", SP_ENTITY_ID, "_idp-logout-2"))))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_REPLAYED));
    }

    @Test
    void rejectsAnUnsolicitedLogoutResponse() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(
                        responseInput(logoutResponse("_response-4", SP_ENTITY_ID, "_unknown-request"))))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_UNKNOWN));
    }

    @Test
    void rejectsALogoutResponseFromAnotherServiceProvider() {
        requests.registerLogout("_idp-logout-3", client, null);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(
                        responseInput(logoutResponse("_response-5", OTHER_SP_ENTITY_ID, "_idp-logout-3"))))
                .withMessageContaining("does not answer a request of this service provider");
    }

    @Test
    void rejectsALogoutResponseWithoutInResponseTo() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(responseInput(logoutResponse("_response-6", SP_ENTITY_ID, null))))
                .withMessageContaining("InResponseTo");
    }

    private SamlLogoutInput postInput(LogoutRequest request, String relayState) {
        return new SamlLogoutInput(
                SamlBinding.HTTP_POST, SamlTestRequests.post(SamlTestRequests.document(request)), null, relayState,
                null, null, null);
    }

    private SamlLogoutInput redirectInput(LogoutRequest request, String relayState) {
        return new SamlLogoutInput(
                SamlBinding.HTTP_REDIRECT, SamlTestRequests.redirect(SamlTestRequests.document(request)), null,
                relayState, null, null, null);
    }

    private SamlLogoutInput responseInput(LogoutResponse response) {
        Document document = SamlTestRequests.document(response);
        return new SamlLogoutInput(
                SamlBinding.HTTP_POST, null, SamlTestRequests.post(document), null, null, null, null);
    }

    private static LogoutRequest logoutRequest(String id, String issuer) {
        LogoutRequest request = SamlTestRequests.logoutRequest(id, issuer, NOW);
        request.setDestination(BASE_URL + SLO_PATH);
        request.setNotOnOrAfter(NOW.plusSeconds(60));
        return request;
    }

    private static LogoutResponse logoutResponse(String id, String issuer, String inResponseTo) {
        LogoutResponse response = SamlTestRequests.logoutResponse(id, issuer, inResponseTo);
        response.setDestination(BASE_URL + SLO_PATH);
        return response;
    }

    private static SamlProperties properties() {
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
                false);
    }
}