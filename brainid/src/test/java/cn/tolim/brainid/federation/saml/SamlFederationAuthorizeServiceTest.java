package cn.tolim.brainid.federation.saml;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.xml.impl.BasicParserPool;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SamlFederationAuthorizeServiceTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.test/metadata";
    private static final String OAUTH_URL = "https://idp.example.test/oauth";
    private static final String BASE_URL = "https://oauth.example.test";
    private static final String SP_ENTITY_ID =
            BASE_URL + "/apis/brainid.tolim.cn/v1alpha1/sign/federation/saml/idp-1";
    private static final String ACS_URL = SP_ENTITY_ID + "/acs";

    private static final Pattern REQUEST_ID = Pattern.compile("ID=\"([^\"]+)\"");

    private InMemoryIdpRepository idpRepository;
    private InMemoryRequestStore requestStore;
    private SamlFederationAuthorizeService service;

    @BeforeAll
    static void bootstrapOpenSaml() {
        SamlBootstrap.initialize();
    }

    @BeforeEach
    void setUp() throws Exception {
        idpRepository = new InMemoryIdpRepository(enabledIdp(true));
        requestStore = new InMemoryRequestStore();
        service = new SamlFederationAuthorizeService(idpRepository, requestStore, protocol());
    }

    @Test
    void authorizeRedirectsToTheIdentityProviderWithADeflatedRequest() throws Exception {
        String location = service.authorize("idp-1", BASE_URL, "/apps/console");

        assertThat(location).startsWith(OAUTH_URL + "?SAMLRequest=");
        String requestXml = samlRequestXml(location);
        assertThat(requestXml)
                .contains("Destination=\"" + OAUTH_URL + "\"")
                .contains("AssertionConsumerServiceURL=\"" + ACS_URL + "\"")
                .contains("ProtocolBinding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\"")
                .contains(SP_ENTITY_ID)
                .doesNotContain(IDP_ENTITY_ID)
                .contains("AllowCreate=\"true\"");

        Matcher matcher = REQUEST_ID.matcher(requestXml);
        assertThat(matcher.find()).isTrue();
        SamlFederationRequest saved = requestStore.lastSaved;
        assertThat(saved).isNotNull();
        assertThat(saved.requestId()).isEqualTo(matcher.group(1));
        assertThat(saved.idpId()).isEqualTo("idp-1");
        assertThat(saved.audience()).isEqualTo(SP_ENTITY_ID);
        assertThat(saved.acsUrl()).isEqualTo(ACS_URL);
        assertThat(saved.relayState()).isEqualTo("/apps/console");
        assertThat(requestStore.lastTtlSeconds)
                .isBetween(300, 600);
    }

    @Test
    void authorizeDisallowsProvisioningWhenJitIsDisabled() throws Exception {
        idpRepository = new InMemoryIdpRepository(enabledIdp(false));
        service = new SamlFederationAuthorizeService(idpRepository, requestStore, protocol());

        String location = service.authorize("idp-1", BASE_URL, null);

        assertThat(samlRequestXml(location)).contains("AllowCreate=\"false\"");
        assertThat(requestStore.lastSaved.relayState()).isNull();
    }

    @Test
    void authorizeRejectsAnUnknownIdentityProvider() {
        assertThatThrownBy(() -> service.authorize("missing", BASE_URL, null))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_IDP_UNAVAILABLE"));
        assertThat(requestStore.lastSaved).isNull();
    }

    @Test
    void authorizeRejectsAnAbsoluteRelayState() {
        assertThatThrownBy(() -> service.authorize("idp-1", BASE_URL,
                "https://evil.example.test/landing"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_RELAY_STATE_INVALID"));
        assertThat(requestStore.lastSaved).isNull();
    }

    private static SamlFederationProtocol protocol() throws Exception {
        BasicParserPool parserPool = new BasicParserPool();
        parserPool.initialize();
        return new SamlFederationProtocol(parserPool,
                new SamlFederationProtocol.HTTPRedirectSignEncoder());
    }

    private static String samlRequestXml(String location) throws Exception {
        String samlRequest = null;
        for (String parameter : URI.create(location).getRawQuery().split("&")) {
            if (parameter.startsWith("SAMLRequest=")) {
                samlRequest = parameter.substring("SAMLRequest=".length());
            }
        }
        assertThat(samlRequest).isNotNull();
        byte[] deflated = Base64.getDecoder().decode(
                URLDecoder.decode(samlRequest, StandardCharsets.UTF_8));
        Inflater inflater = new Inflater(true);
        inflater.setInput(deflated);
        ByteArrayOutputStream inflated = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (!inflater.finished()) {
            int read = inflater.inflate(buffer);
            inflated.write(buffer, 0, read);
        }
        inflater.end();
        return inflated.toString(StandardCharsets.UTF_8);
    }

    private static UpstreamSamlIdp enabledIdp(boolean jitEnabled) {
        return new UpstreamSamlIdp("idp-1", "inst-1", "Corporate IdP", IDP_ENTITY_ID, OAUTH_URL,
                null, "unused-in-authorize",
                "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                new SamlAttributeMapping("uid", "mail", "displayName"), jitEnabled,
                UpstreamSamlIdp.ENABLED);
    }

    private static final class InMemoryIdpRepository implements UpstreamSamlIdpRepository {

        private final UpstreamSamlIdp idp;

        private InMemoryIdpRepository(UpstreamSamlIdp idp) {
            this.idp = idp;
        }

        @Override
        public UpstreamSamlIdp findEnabled(String id) {
            return idp != null && idp.id().equals(id) ? idp : null;
        }
    }

    private static final class InMemoryRequestStore implements SamlFederationRequestStore {

        private SamlFederationRequest lastSaved;
        private int lastTtlSeconds;

        @Override
        public void save(SamlFederationRequest request, int ttlSeconds) {
            this.lastSaved = request;
            this.lastTtlSeconds = ttlSeconds;
        }

        @Override
        public SamlFederationRequest consume(String requestId) {
            return null;
        }
    }
}