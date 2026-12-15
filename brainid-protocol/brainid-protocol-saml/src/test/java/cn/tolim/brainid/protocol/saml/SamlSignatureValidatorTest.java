package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.crypto.XMLSigningUtil;
import org.opensaml.xmlsec.SignatureSigningConfiguration;
import org.opensaml.xmlsec.impl.BasicSignatureSigningConfiguration;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import se.swedenconnect.opensaml.xmlsec.signature.support.SAMLObjectSigner;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.mockito.Mockito;

class SamlSignatureValidatorTest {

  private static RsaUtils.RsaResult spKeys;
  private static String spCertPem;

  @BeforeAll
  static void setup() throws Exception {
    RsaUtils.RsaResult idpKeys = RsaUtils.getKeys(2048);
    spKeys = RsaUtils.getKeys(2048);
    X500Principal principal =
        CertUtils.buildX500Principal("sp", "SP", "Jinan", "Shandong", "CN", "Identity");
    Date now = new Date();
    spCertPem =
        CertUtils.getCertificate(
            principal,
            principal,
            BigInteger.valueOf(System.currentTimeMillis()),
            now,
            new Date(now.getTime() + 86_400_000L),
            spKeys.getPublicKey(),
            spKeys.getPrivateKey());
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = Mockito.mock(ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    OpenSamlRuntime.ensureInitialized();
  }

  @Test
  void validatesSignedRedirectRequest() throws Exception {
    String xml =
        "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\"_req1\""
            + " Version=\"2.0\" IssueInstant=\"2026-12-15T00:00:00Z\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>";
    String encoded = encoded(xml);
    String query = "SAMLRequest=" + java.net.URLEncoder.encode(encoded, StandardCharsets.UTF_8);
    query += "&SigAlg=" + java.net.URLEncoder.encode(
        SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256, StandardCharsets.UTF_8);
    byte[] signature =
        XMLSigningUtil.signWithURI(
            spCredential(),
            SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256,
            query.getBytes(StandardCharsets.UTF_8));
    String signatureValue = java.util.Base64.getEncoder().encodeToString(signature);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    request.setQueryString(
        query
            + "&Signature="
            + java.net.URLEncoder.encode(signatureValue, StandardCharsets.UTF_8));
    request.setParameter("SAMLRequest", encoded);
    request.setParameter("SigAlg", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
    request.setParameter("Signature", signatureValue);
    AuthnRequest authnRequest =
        (AuthnRequest) XMLObjectSupport.buildXMLObject(AuthnRequest.DEFAULT_ELEMENT_NAME);

    assertThatCode(
            () ->
                new SamlSignatureValidator()
                    .validate(request, authnRequest, config(), false))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsUnsignedRequestWhenRequired() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    AuthnRequest authnRequest =
        (AuthnRequest) XMLObjectSupport.buildXMLObject(AuthnRequest.DEFAULT_ELEMENT_NAME);

    assertThatThrownBy(
            () ->
                new SamlSignatureValidator()
                    .validate(request, authnRequest, config(), true))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("SIGNATURE_REQUIRED");
  }

  @Test
  void validatesSignedPostRequest() throws Exception {
    AuthnRequest authnRequest =
        (AuthnRequest) XMLObjectSupport.buildXMLObject(AuthnRequest.DEFAULT_ELEMENT_NAME);
    authnRequest.setID("_post1");
    authnRequest.setIssueInstant(Instant.now());
    BasicX509Credential credential = spCredential();
    BasicSignatureSigningConfiguration signingConfig = new BasicSignatureSigningConfiguration();
    signingConfig.setSignatureAlgorithms(
        java.util.List.of(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256));
    signingConfig.setSignatureReferenceDigestMethods(
        java.util.List.of(SignatureConstants.ALGO_ID_DIGEST_SHA256));
    signingConfig.setSignatureCanonicalizationAlgorithm(
        SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
    signingConfig.setSigningCredentials(java.util.List.of(credential));
    SAMLObjectSigner.sign(authnRequest, credential, signingConfig);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/sso");

    org.assertj.core.api.Assertions.assertThatCode(
            () ->
                new SamlSignatureValidator()
                    .validate(request, authnRequest, config(), false))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsTamperedRedirectSignature() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    request.setQueryString("SAMLRequest=abc&SigAlg=" + SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256 + "&Signature=AAAA");
    request.setParameter("SAMLRequest", "abc");
    request.setParameter("SigAlg", SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
    request.setParameter("Signature", "AAAA");
    AuthnRequest authnRequest =
        (AuthnRequest) XMLObjectSupport.buildXMLObject(AuthnRequest.DEFAULT_ELEMENT_NAME);

    assertThatThrownBy(
            () ->
                new SamlSignatureValidator()
                    .validate(request, authnRequest, config(), false))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("SIGNATURE_INVALID");
  }

  private String encoded(String xml) throws Exception {
    java.io.ByteArrayOutputStream compressed = new java.io.ByteArrayOutputStream();
    try (java.util.zip.DeflaterOutputStream deflater =
        new java.util.zip.DeflaterOutputStream(
            compressed, new java.util.zip.Deflater(java.util.zip.Deflater.DEFAULT_COMPRESSION, true))) {
      deflater.write(xml.getBytes(StandardCharsets.UTF_8));
    }
    return java.util.Base64.getEncoder().encodeToString(compressed.toByteArray());
  }

  private BasicX509Credential spCredential() throws Exception {
    return new BasicX509Credential(
        CertUtils.loadCertFromString(spCertPem), spKeys.getPrivateKey());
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
        .sloUrl("https://sp.example.com/slo")
        .spSigningCertificate(spCertPem)
        .requireSignedRequests(true)
        .configured(true)
        .build();
  }
}
