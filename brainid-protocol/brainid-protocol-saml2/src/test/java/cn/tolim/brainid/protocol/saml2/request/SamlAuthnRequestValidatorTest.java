package cn.tolim.brainid.protocol.saml2.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.protocol.saml2.InMemoryProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.MutableClock;
import cn.tolim.brainid.protocol.saml2.SamlTestRequests;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.service.StoredSamlClientDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

class SamlAuthnRequestValidatorTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String BASE_URL = "https://idp.example.com";
    private static final String SP_ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";
    private static final String SLO_URL = "https://sp.example.com/slo";
    private static final String SSO_PATH = "/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/sso";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final MutableClock clock = new MutableClock(NOW);
    private final SamlProperties properties = new SamlProperties(
            IDP_ENTITY_ID,
            URI.create(BASE_URL),
            null,
            null,
            null,
            "saml2-validator-test",
            URI.create("/login"),
            "satoken",
            Duration.ofMinutes(5),
            Duration.ofMinutes(15),
            Duration.ofMinutes(2),
            false);

    private SamlAuthnRequestValidator validator;

    @BeforeEach
    void setUp() {
        InMemoryProtocolClientConfigRepository repository = new InMemoryProtocolClientConfigRepository();
        repository.register(InMemoryProtocolClientConfigRepository.config(
                42L, SP_ENTITY_ID, ACS_URL, SLO_URL, null, Map.of()));
        validator = new SamlAuthnRequestValidator(
                new StoredSamlClientDirectory(repository, new SpMetadataParser(new SamlXmlParser())),
                properties,
                clock);
    }

    @Test
    void resolvesTheIssuingServiceProvider() {
        SamlClient client = validator.validate(request("_request-1"));

        assertThat(client.clientId()).isEqualTo(42L);
        assertThat(client.acsUrl()).isEqualTo(ACS_URL);
    }

    @Test
    void rejectsAnUnknownServiceProvider() {
        SamlAuthnRequest request = request("_request-2", "https://unknown.example.com/metadata", null, null);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.CLIENT_UNKNOWN));
    }

    @Test
    void rejectsADestinationThatIsNotTheIdpEndpoint() {
        SamlAuthnRequest request = request("_request-3", SP_ENTITY_ID, "https://other.example.com/sso", null);

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .withMessageContaining("Destination");
    }

    @Test
    void acceptsTheConfiguredDestination() {
        SamlAuthnRequest request = request("_request-4", SP_ENTITY_ID, BASE_URL + SSO_PATH, null);

        assertThat(validator.validate(request).clientId()).isEqualTo(42L);
    }

    @Test
    void rejectsAnAssertionConsumerServiceThatIsNotRegistered() {
        SamlAuthnRequest request = request("_request-5", SP_ENTITY_ID, null, "https://attacker.example/acs");

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.code())
                        .isEqualTo(SamlErrorCodes.REQUEST_ACS_MISMATCH));
    }

    @Test
    void acceptsTheRegisteredAssertionConsumerService() {
        assertThat(validator.validate(request("_request-6", SP_ENTITY_ID, null, ACS_URL)).clientId()).isEqualTo(42L);
    }

    @Test
    void rejectsAProtocolBindingThatCannotCarryTheResponse() {
        SamlAuthnRequest request = request("_request-7", SP_ENTITY_ID, null, null);
        SamlAuthnRequest redirectBound = new SamlAuthnRequest(
                request.id(),
                request.issuer(),
                request.destination(),
                request.assertionConsumerServiceUrl(),
                SamlBinding.HTTP_REDIRECT.uri(),
                request.nameIdFormat(),
                request.issueInstant(),
                request.passive(),
                request.forceAuthn(),
                request.signed(),
                request.document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(redirectBound))
                .satisfies(exception -> assertThat(exception.statusCode()).isEqualTo(SamlStatus.UNSUPPORTED_BINDING));
    }

    @Test
    void rejectsAnUnsupportedNameIdFormat() {
        SamlAuthnRequest request = new SamlAuthnRequest(
                "_request-8", SP_ENTITY_ID, null, null, null,
                "urn:oasis:names:tc:SAML:2.0:nameid-format:transient", NOW, false, false, false, document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.statusCode())
                        .isEqualTo(SamlStatus.INVALID_NAME_ID_POLICY));
    }

    @Test
    void rejectsAnIssueInstantFromTheFuture() {
        SamlAuthnRequest request = new SamlAuthnRequest(
                "_request-9", SP_ENTITY_ID, null, null, null, null,
                NOW.plus(Duration.ofMinutes(5)), false, false, false, document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .withMessageContaining("future");
    }

    @Test
    void rejectsAnExpiredIssueInstant() {
        SamlAuthnRequest request = new SamlAuthnRequest(
                "_request-10", SP_ENTITY_ID, null, null, null, null,
                NOW.minus(Duration.ofMinutes(16)), false, false, false, document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.REQUEST_EXPIRED));
    }

    @Test
    void rejectsPassiveAuthentication() {
        SamlAuthnRequest request = new SamlAuthnRequest(
                "_request-11", SP_ENTITY_ID, null, null, null, null, NOW, true, false, false, document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.statusCode()).isEqualTo(SamlStatus.NO_PASSIVE));
    }

    @Test
    void rejectsForcedReAuthentication() {
        SamlAuthnRequest request = new SamlAuthnRequest(
                "_request-12", SP_ENTITY_ID, null, null, null, null, NOW, false, true, false, document());

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> validator.validate(request))
                .satisfies(exception -> assertThat(exception.statusCode()).isEqualTo(SamlStatus.REQUEST_DENIED));
    }

    private static SamlAuthnRequest request(String id) {
        return request(id, SP_ENTITY_ID, null, null);
    }

    private static SamlAuthnRequest request(String id, String issuer, String destination, String acsUrl) {
        return new SamlAuthnRequest(id, issuer, destination, acsUrl, null, null, NOW, false, false, false, document());
    }

    private static Document document() {
        return SamlTestRequests.document(SamlTestRequests.authnRequest("_document", SP_ENTITY_ID, NOW));
    }
}