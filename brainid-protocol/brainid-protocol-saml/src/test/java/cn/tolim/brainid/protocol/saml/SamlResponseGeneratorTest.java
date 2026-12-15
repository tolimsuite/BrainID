package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import javax.xml.parsers.DocumentBuilderFactory;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.EncryptedAssertion;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.encryption.Decrypter;
import org.opensaml.saml.saml2.encryption.EncryptedElementTypeEncryptedKeyResolver;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.keyinfo.impl.StaticKeyInfoCredentialResolver;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.mockito.Mockito;
import org.springframework.security.core.authority.AuthorityUtils;
import org.w3c.dom.Document;

class SamlResponseGeneratorTest {

  @Test
  void generatesSignedResponseWithNameIdAndAttributes() throws Exception {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = Mockito.mock(ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    SamlResponse response =
        new SamlResponseGenerator()
            .generate(config(), user(), request(), "session-id");

    assertThat(response.acsUrl()).isEqualTo("https://sp.example.com/acs");
    assertThat(response.relayState()).isEqualTo("relay-1");
    byte[] xml = Base64.getDecoder().decode(response.samlResponseBase64());
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    Document document =
        factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
    String samlAssertion = "urn:oasis:names:tc:SAML:2.0:assertion";
    assertThat(document.getElementsByTagNameNS(samlAssertion, "Assertion").getLength())
        .isEqualTo(1);
    assertThat(
            document
                .getElementsByTagNameNS("http://www.w3.org/2000/09/xmldsig#", "Signature")
                .getLength())
        .isEqualTo(1);
    assertThat(
            document
                .getElementsByTagNameNS("http://www.w3.org/2000/09/xmldsig#", "X509Certificate")
                .getLength())
        .isEqualTo(1);
    assertThat(document.getElementsByTagNameNS(samlAssertion, "NameID").item(0).getTextContent())
        .isEqualTo("alice");
    assertThat(document.getElementsByTagNameNS(samlAssertion, "Audience").item(0).getTextContent())
        .isEqualTo("https://sp.example.com");
    assertThat(document.getElementsByTagNameNS(samlAssertion, "Attribute").getLength())
        .isGreaterThanOrEqualTo(2);
    assertThat(new String(xml, StandardCharsets.UTF_8)).contains("alice@example.com");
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
        .nameIdFormat(SamlNameIdFormat.UNSPECIFIED)
        .nameIdValueType(SamlNameIdValueType.USERNAME)
        .assertionTimeToLive(Duration.ofMinutes(5))
        .signAssertion(true)
        .signingPrivateKey(CertUtils.encodePem(keys.getPrivateKey()))
        .signingCertificate(cert)
        .configured(true)
        .build();
  }

  private UserDetails user() {
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            null,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    user.setEmail("alice@example.com");
    return user;
  }

  private SamlAuthnRequest request() {
    return SamlAuthnRequest.builder()
        .id("_req1")
        .issuer("https://sp.example.com")
        .assertionConsumerServiceUrl("https://sp.example.com/acs")
        .relayState("relay-1")
        .issueInstant(Instant.now())
        .build();
 }

  @Test
  void generatesUnsolicitedResponseForIdpInitiatedSso() throws Exception {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = Mockito.mock(ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    SamlAuthnRequest unsolicited = SamlAuthnRequest.builder().relayState("relay-2").build();

    SamlResponse response =
        new SamlResponseGenerator().generate(config(), user(), unsolicited, "session-id");

    byte[] xml = Base64.getDecoder().decode(response.samlResponseBase64());
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    Document document =
        factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
    assertThat(document.getDocumentElement().getAttribute("InResponseTo")).isEmpty();
    assertThat(document.getElementsByTagNameNS("urn:oasis:names:tc:SAML:2.0:assertion", "NameID").getLength())
        .isEqualTo(1);
    assertThat(response.relayState()).isEqualTo("relay-2");
 }

  @Test
  void generatesEncryptedAssertionDecryptableBySp() throws Exception {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = Mockito.mock(ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    RsaUtils.RsaResult spKeys = RsaUtils.getKeys(2048);
    X500Principal spPrincipal =
        CertUtils.buildX500Principal("sp", "SP", "Jinan", "Shandong", "CN", "Identity");
    Date now = new Date();
    String spCert =
        CertUtils.getCertificate(
            spPrincipal,
            spPrincipal,
            BigInteger.valueOf(System.currentTimeMillis()),
            now,
            new Date(now.getTime() + 86_400_000L),
            spKeys.getPublicKey(),
            spKeys.getPrivateKey());
    SamlProtocolConfig encryptedConfig = config();
    encryptedConfig.setEncryptAssertion(true);
    encryptedConfig.setSpEncryptionCertificate(spCert);

    SamlResponse response =
        new SamlResponseGenerator()
            .generate(encryptedConfig, user(), request(), "session-id");

    byte[] xml = Base64.getDecoder().decode(response.samlResponseBase64());
    XMLObject parsed =
        XMLObjectSupport.unmarshallFromInputStream(
            XMLObjectProviderRegistrySupport.getParserPool(), new ByteArrayInputStream(xml));
    Response samlResponse = (Response) parsed;
    assertThat(samlResponse.getAssertions()).isEmpty();
    assertThat(samlResponse.getEncryptedAssertions()).hasSize(1);
    EncryptedAssertion encryptedAssertion = samlResponse.getEncryptedAssertions().get(0);
    BasicX509Credential spCredential =
        new BasicX509Credential(CertUtils.loadCertFromString(spCert), spKeys.getPrivateKey());
    Decrypter decrypter =
        new Decrypter(
            null,
            new StaticKeyInfoCredentialResolver(spCredential),
            new EncryptedElementTypeEncryptedKeyResolver());
    Assertion assertion = decrypter.decrypt(encryptedAssertion);
    assertThat(assertion.getSubject().getNameID().getValue()).isEqualTo("alice");
    assertThat(assertion.getSignature()).isNotNull();
  }
}
