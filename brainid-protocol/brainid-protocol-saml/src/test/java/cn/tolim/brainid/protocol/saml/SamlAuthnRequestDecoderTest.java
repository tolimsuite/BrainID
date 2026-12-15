package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SamlAuthnRequestDecoderTest {

  @Test
  void decodesRedirectBindingRequest() throws Exception {
    String issueInstant = DateTimeFormatter.ISO_INSTANT.format(Instant.now());
    String xml =
        "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\""
            + " ID=\"_req1\" Version=\"2.0\" IssueInstant=\""
            + issueInstant
            + "\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer>"
            + "</saml2p:AuthnRequest>";
    ByteArrayOutputStream compressed = new ByteArrayOutputStream();
    try (DeflaterOutputStream deflater =
        new DeflaterOutputStream(compressed, new Deflater(Deflater.DEFAULT_COMPRESSION, true))) {
      deflater.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    String encoded = Base64.getEncoder().encodeToString(compressed.toByteArray());
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    request.setParameter("SAMLRequest", encoded);
    request.setParameter("RelayState", "relay-1");

    SamlAuthnRequest decoded = new SamlAuthnRequestDecoder().decode(request, config());

    assertThat(decoded.getId()).isEqualTo("_req1");
    assertThat(decoded.getIssuer()).isEqualTo("https://sp.example.com");
    assertThat(decoded.getRelayState()).isEqualTo("relay-1");
  }

  private SamlProtocolConfig config() {
    return SamlProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("SAML")
        .spEntityId("https://sp.example.com")
        .acsUrl("https://sp.example.com/acs")
        .requireSignedRequests(false)
        .configured(true)
        .build();
  }
}
