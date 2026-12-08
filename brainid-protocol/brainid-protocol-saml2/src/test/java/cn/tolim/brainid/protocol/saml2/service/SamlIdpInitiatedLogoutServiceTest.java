package cn.tolim.brainid.protocol.saml2.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.FakeSamlSessionTerminator;
import cn.tolim.brainid.protocol.saml2.FakeSamlSubjectResolver;
import cn.tolim.brainid.protocol.saml2.InMemoryProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.InMemorySamlRequestRepository;
import cn.tolim.brainid.protocol.saml2.MutableClock;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutRequestBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SamlIdpInitiatedLogoutServiceTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String BASE_URL = "https://idp.example.com";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SP_SLO_URL = "https://sp.example.com/slo";
    private static final String CLIENT_WITHOUT_SLO = "https://no-slo.example.com/metadata";
    private static final String IDP_KEY_ID = "saml2-idp-logout-test";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final ProtocolSubject ALICE = new ProtocolSubject(7L, "acme", "alice", "Alice Doe");

    private final MutableClock clock = new MutableClock(NOW);
    private final FakeSamlSubjectResolver subjectResolver = new FakeSamlSubjectResolver();
    private final FakeSamlSessionTerminator terminator = new FakeSamlSessionTerminator();
    private final InMemorySamlRequestRepository repository = new InMemorySamlRequestRepository();

    private CryptoFacade crypto;
    private SamlIdpInitiatedLogoutService service;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(IDP_KEY_ID, 2048);
        InMemoryProtocolClientConfigRepository configs = new InMemoryProtocolClientConfigRepository();
        configs.register(InMemoryProtocolClientConfigRepository.config(
                42L, SP_ENTITY_ID, ACS_URL, SP_SLO_URL, null, Map.of()));
        configs.register(InMemoryProtocolClientConfigRepository.config(
                44L, CLIENT_WITHOUT_SLO, ACS_URL, null, null, Map.of()));
        SamlXmlParser parser = new SamlXmlParser();
        SamlProperties properties = properties();
        service = new SamlIdpInitiatedLogoutService(
                new StoredSamlClientDirectory(configs, new SpMetadataParser(parser)),
                subjectResolver,
                new SamlRequestStore(repository, properties, clock),
                new SamlLogoutRequestBuilder(properties, crypto, new SamlSigner(crypto, IDP_KEY_ID), clock),
                terminator);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void sendsASignedLogoutRequestToTheServiceProviderAndTerminatesTheSession() {
        subjectResolver.setSubject(ALICE);

        SamlResult result = service.logout(42L, "relay-idp");

        assertThat(result).isInstanceOf(SamlResult.PostForm.class);
        assertThat(((SamlResult.PostForm) result).html())
                .contains("action=\"" + SP_SLO_URL + "\"")
                .contains("name=\"SAMLRequest\"")
                .contains("name=\"RelayState\" value=\"relay-idp\"");
        assertThat(terminator.terminations()).isEqualTo(1);
        assertThat(repository.size()).isEqualTo(1);
    }

    @Test
    void doesNothingWithoutAnAuthenticatedSession() {
        SamlResult result = service.logout(42L, null);

        assertThat(result).isInstanceOf(SamlResult.NoContent.class);
        assertThat(terminator.terminations()).isZero();
        assertThat(repository.size()).isZero();
    }

    @Test
    void rejectsAnUnknownClient() {
        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(999L, null))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_UNKNOWN));
    }

    @Test
    void rejectsAClientWithoutASingleLogoutService() {
        subjectResolver.setSubject(ALICE);

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> service.logout(44L, null))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_MISCONFIGURED));
        assertThat(terminator.terminations()).isZero();
    }

    @Test
    void rejectsAnOversizedRelayState() {
        subjectResolver.setSubject(ALICE);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> service.logout(42L, "r".repeat(81)))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.RELAY_STATE_INVALID));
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