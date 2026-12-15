package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.math.BigInteger;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.w3c.dom.Document;

class SamlMetadataGeneratorTest {

  @Test
  void publishesEntityIdEndpointsAndSigningCertificate() throws Exception {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = org.mockito.Mockito.mock(ApplicationContext.class);
    org.mockito.Mockito.when(applicationContext.getBean(SupportProperties.class))
        .thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);

    String metadata = new SamlMetadataGenerator().generate(config());
    Document document =
        DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(new ByteArrayInputStream(metadata.getBytes(StandardCharsets.UTF_8)));

    assertThat(document.getDocumentElement().getAttribute("entityID"))
        .isEqualTo("https://portal.example.com/apis/brainid.tolim.cn/" + cn.tolim.brainid.support.Version.VERSION + "/authorize/saml/app-code");
    assertThat(metadata)
        .contains("https://portal.example.com/apis/brainid.tolim.cn/" + cn.tolim.brainid.support.Version.VERSION + "/authorize/saml/app-code/sso")
        .contains("<ds:X509Certificate>")
        .contains("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")
        .contains("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
        .contains("/authorize/saml/app-code/slo")
        .contains("SingleLogoutService");
  }

  private SamlProtocolConfig config() throws Exception {
    RsaUtils.RsaResult keys = RsaUtils.getKeys(2048);
    X500Principal principal =
        CertUtils.buildX500Principal("test", "BrainID", "Jinan", "Shandong", "CN", "Identity");
    Date now = new Date();
    String cert =
        CertUtils.getCertificate(
            principal,
            principal,
            BigInteger.valueOf(System.currentTimeMillis()),
            now,
            new Date(now.getTime() + 86_400_000L),
            keys.getPublicKey(),
            keys.getPrivateKey());
    return SamlProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("SAML")
        .spEntityId("https://sp.example.com")
        .acsUrl("https://sp.example.com/acs")
        .signingCertificate(cert)
        .configured(true)
        .build();
  }
}
