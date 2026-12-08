package cn.tolim.brainid.protocol.saml2.metadata;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SamlMetadataServiceTest {

    private static final String ENTITY_ID = "https://idp.example.com/saml2/metadata";
    private static final String KEY_ID = "saml-metadata-test";

    private CryptoFacade crypto;
    private SamlMetadataService metadata;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        crypto.signatures().ensureRsaKey(KEY_ID, 2048);
        SamlProperties properties = new SamlProperties(
                ENTITY_ID,
                URI.create("https://idp.example.com"),
                null,
                null,
                null,
                KEY_ID,
                URI.create("/login"),
                "satoken",
                Duration.ofMinutes(5),
                Duration.ofMinutes(15),
                Duration.ofMinutes(2),
                false);
        metadata = new SamlMetadataService(properties, crypto);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void exposesTheIdpDescriptorAndVersionedEndpoints() {
        String xml = metadata.metadata();

        assertThat(xml)
                .contains("entityID=\"" + ENTITY_ID + "\"")
                .contains("<md:IDPSSODescriptor")
                .contains("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")
                .contains("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
                .contains("/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/sso")
                .contains("/apis/brainid.tolim.cn/0.1.0-alpha.1/saml2/slo")
                .contains("<ds:KeyValue>")
                .contains("<ds:RSAKeyValue>")
                .contains("use=\"signing\"")
                .contains(SamlMetadataService.PERSISTENT_NAME_ID_FORMAT);
    }
}