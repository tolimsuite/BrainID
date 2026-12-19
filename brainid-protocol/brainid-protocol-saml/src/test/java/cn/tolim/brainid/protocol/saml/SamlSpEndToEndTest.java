package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.protocol.saml.endpoint.SamlSloEndpointFilter;
import cn.tolim.brainid.protocol.saml.endpoint.SamlSsoEndpointFilter;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import net.shibboleth.shared.xml.SerializeSupport;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.encryption.Decrypter;
import org.opensaml.saml.saml2.encryption.EncryptedElementTypeEncryptedKeyResolver;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.crypto.XMLSigningUtil;
import org.opensaml.xmlsec.keyinfo.impl.StaticKeyInfoCredentialResolver;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

class SamlSpEndToEndTest {

  private static RsaUtils.RsaResult idpKeys;
  private static RsaUtils.RsaResult spSigningKeys;
  private static RsaUtils.RsaResult spEncryptionKeys;
  private static String idpCert;
  private static String idpPrivateKey;
  private static String spSigningCert;
  private static String spEncryptionCert;
  private static String spEncryptionPrivateKey;
  private static SamlProtocolConfig config;

  @BeforeAll
  static void setup() throws Exception {
    idpKeys = RsaUtils.getKeys(2048);
    spSigningKeys = RsaUtils.getKeys(2048);
    spEncryptionKeys = RsaUtils.getKeys(2048);
    idpCert = certificate(idpKeys, "idp");
    idpPrivateKey = CertUtils.encodePem(idpKeys.getPrivateKey());
    spSigningCert = certificate(spSigningKeys, "sp-sign");
    spEncryptionCert = certificate(spEncryptionKeys, "sp-enc");
    spEncryptionPrivateKey = CertUtils.encodePem(spEncryptionKeys.getPrivateKey());
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    org.springframework.context.ApplicationContext applicationContext =
        Mockito.mock(org.springframework.context.ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    OpenSamlRuntime.ensureInitialized();
    config = config();
  }

  @AfterEach
  void cleanup() {
    ApplicationContextHolder.resetContext();
    SecurityContextHolder.clearContext();
  }

  @Test
  void signedAuthnRequestProducesEncryptedSignedAssertion() throws Exception {
    ApplicationContextHolder.setContext(context());
    String requestId = "_req-e2e";
    String ssoUrl = SamlEndpointUrls.ssoUrl("app-code");
    String xml =
        "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\""
            + requestId
            + "\" Version=\"2.0\" IssueInstant=\""
            + DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            + "\" Destination=\""
            + ssoUrl
            + "\" AssertionConsumerServiceURL=\"https://sp.example.com/acs\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>";
    String signedUrl =
        SamlRedirectBinding.encodeSignedRedirect(
            ssoUrl,
            "SAMLRequest",
            xml,
            "relay-e2e",
            spSigningCredential());
    SamlSsoEndpointFilter filter =
        new SamlSsoEndpointFilter(
            request -> true,
            new SamlAuthnRequestDecoder(),
            new SamlRequestValidator(new InMemorySamlReplayCache()),
            new SamlResponseGenerator(),
            mock(AuditEventPublish.class));
    MockHttpServletResponse response = new MockHttpServletResponse();
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    filter.doFilter(signedRequest(signedUrl, "/sso"), response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(200);
    String html = response.getContentAsString();
    String encoded = hiddenInput(html, "SAMLResponse");
    String relayState = hiddenInput(html, "RelayState");
    assertThat(relayState).isEqualTo("relay-e2e");
    Response samlResponse = parseResponse(encoded);
    assertThat(samlResponse.getInResponseTo()).isEqualTo(requestId);
    assertThat(samlResponse.getAssertions()).isEmpty();
    assertThat(samlResponse.getEncryptedAssertions()).hasSize(1);
    BasicX509Credential spEncryptionCredential =
        new BasicX509Credential(
            CertUtils.loadCertFromString(spEncryptionCert), spEncryptionKeys.getPrivateKey());
    Decrypter decrypter =
        new Decrypter(
            null,
            new StaticKeyInfoCredentialResolver(spEncryptionCredential),
            new EncryptedElementTypeEncryptedKeyResolver());
    Assertion assertion = decrypter.decrypt(samlResponse.getEncryptedAssertions().get(0));
    BasicX509Credential idpCredential =
        new BasicX509Credential(CertUtils.loadCertFromString(idpCert));
    String assertionXml =
        SerializeSupport.nodeToString(XMLObjectSupport.marshall(assertion));
    Assertion parsedAssertion =
        (Assertion)
            XMLObjectSupport.unmarshallFromInputStream(
                XMLObjectProviderRegistrySupport.getParserPool(),
                new ByteArrayInputStream(assertionXml.getBytes(StandardCharsets.UTF_8)));
    SignatureValidator.validate(parsedAssertion.getSignature(), idpCredential);
    assertThat(assertion.getSubject().getNameID().getValue()).isEqualTo("alice");
    assertThat(assertion.getAttributeStatements()).isNotEmpty();
  }

  @Test
  void signedLogoutRequestLogsOutAndReturnsSignedLogoutResponse() throws Exception {
    ApplicationContextHolder.setContext(context());
    String logoutId = "_logout-e2e";
    String sloUrl = SamlEndpointUrls.sloUrl("app-code");
    String xml =
        "<saml2p:LogoutRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\""
            + logoutId
            + "\" Version=\"2.0\" IssueInstant=\""
            + DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            + "\" Destination=\""
            + sloUrl
            + "\"><saml2:Issuer>https://sp.example.com</saml2:Issuer>"
            + "<saml2:NameID>alice</saml2:NameID></saml2p:LogoutRequest>";
    String signedUrl =
        SamlRedirectBinding.encodeSignedRedirect(
            sloUrl, "SAMLRequest", xml, "relay-logout", spSigningCredential());
    SamlSloEndpointFilter filter =
        new SamlSloEndpointFilter(
            request -> true,
            new SamlLogoutMessageDecoder(new InMemorySamlReplayCache()),
            new SamlLogoutMessageGenerator(),
            mock(AuditEventPublish.class));
    MockHttpServletRequest request = signedRequest(signedUrl, "/slo");
    request.setSession(new MockHttpSession());
    UserDetails user = user();
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(user, null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(302);
    String redirect = response.getRedirectedUrl();
    assertThat(redirect).startsWith("https://sp.example.com/slo?");
    Map<String, String> params = parseParameters(URI.create(redirect).getRawQuery());
    assertThat(params).containsKey("SAMLResponse").containsEntry("RelayState", "relay-logout");
    verifySignedQuery(URI.create(redirect).getRawQuery(), params, idpCredential());
    LogoutResponse logoutResponse = parseLogoutResponse(params.get("SAMLResponse"));
    assertThat(logoutResponse.getInResponseTo()).isEqualTo(logoutId);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void identityProviderInitiatedRelayStateIsHtmlEscaped() throws Exception {
    ApplicationContextHolder.setContext(context());
    SamlSsoEndpointFilter filter =
        new SamlSsoEndpointFilter(
            request -> true,
            new SamlAuthnRequestDecoder(),
            new SamlRequestValidator(new InMemorySamlReplayCache()),
            new SamlResponseGenerator(),
            mock(AuditEventPublish.class));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    request.setParameter("RelayState", "\"><script>alert(document.domain)</script>");
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(200);
    String html = response.getContentAsString();
    assertThat(html).doesNotContain("<script>alert(document.domain)</script>");
    assertThat(html).contains("&lt;script&gt;alert(document.domain)&lt;/script&gt;");
  }

  @Test
  void unauthenticatedRequestLeavesReplayCacheUntouchedAndRetryAfterLoginSucceeds()
      throws Exception {
    ApplicationContextHolder.setContext(context());
    String requestId = "_req-login-retry";
    String ssoUrl = SamlEndpointUrls.ssoUrl("app-code");
    String xml =
        "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\""
            + requestId
            + "\" Version=\"2.0\" IssueInstant=\""
            + DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            + "\" Destination=\""
            + ssoUrl
            + "\" AssertionConsumerServiceURL=\"https://sp.example.com/acs\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>";
    String signedUrl =
        SamlRedirectBinding.encodeSignedRedirect(
            ssoUrl, "SAMLRequest", xml, "relay-login-retry", spSigningCredential());
    SamlSsoEndpointFilter filter =
        new SamlSsoEndpointFilter(
            request -> true,
            new SamlAuthnRequestDecoder(),
            new SamlRequestValidator(new InMemorySamlReplayCache()),
            new SamlResponseGenerator(),
            mock(AuditEventPublish.class));

    AtomicBoolean unauthenticatedChainInvoked = new AtomicBoolean();
    MockHttpServletResponse unauthenticatedResponse = new MockHttpServletResponse();
    filter.doFilter(
        signedRequest(signedUrl, "/sso"),
        unauthenticatedResponse,
        (req, res) -> unauthenticatedChainInvoked.set(true));

    assertThat(unauthenticatedChainInvoked).isTrue();
    assertThat(unauthenticatedResponse.getStatus()).isEqualTo(200);
    assertThat(unauthenticatedResponse.getContentAsString()).isEmpty();

    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletResponse authenticatedResponse = new MockHttpServletResponse();
    filter.doFilter(signedRequest(signedUrl, "/sso"), authenticatedResponse, (req, res) -> {});

    assertThat(authenticatedResponse.getStatus()).isEqualTo(200);
    assertThat(hiddenInput(authenticatedResponse.getContentAsString(), "SAMLResponse"))
        .isNotBlank();
  }

  @Test
  void logoutRequestForAnotherUserDoesNotLogOutCurrentSession() throws Exception {
    ApplicationContextHolder.setContext(context());
    String sloUrl = SamlEndpointUrls.sloUrl("app-code");
    String xml =
        "<saml2p:LogoutRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\"_logout-other\""
            + " Version=\"2.0\" IssueInstant=\""
            + DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            + "\" Destination=\""
            + sloUrl
            + "\"><saml2:Issuer>https://sp.example.com</saml2:Issuer>"
            + "<saml2:NameID>bob</saml2:NameID></saml2p:LogoutRequest>";
    String signedUrl =
        SamlRedirectBinding.encodeSignedRedirect(
            sloUrl, "SAMLRequest", xml, null, spSigningCredential());
    SamlSloEndpointFilter filter =
        new SamlSloEndpointFilter(
            request -> true,
            new SamlLogoutMessageDecoder(new InMemorySamlReplayCache()),
            new SamlLogoutMessageGenerator(),
            mock(AuditEventPublish.class));
    MockHttpServletRequest request = signedRequest(signedUrl, "/slo");
    request.setSession(new MockHttpSession());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user(), null, AuthorityUtils.NO_AUTHORITIES));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
  }

  private static void verifySignedQuery(
      String rawQuery, Map<String, String> params, BasicX509Credential credential) throws Exception {
    String signature = params.get("Signature");
    String sigAlg = params.get("SigAlg");
    String content = rawQuery.substring(0, rawQuery.indexOf("&Signature="));
    boolean valid =
        XMLSigningUtil.verifyWithURI(
            credential,
            sigAlg,
            Base64.getDecoder().decode(signature),
            content.getBytes(StandardCharsets.UTF_8));
    assertThat(valid).isTrue();
    assertThat(sigAlg).isEqualTo(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
  }

  private static LogoutResponse parseLogoutResponse(String encoded) throws Exception {
    String xml = inflate(encoded);
    XMLObject parsed =
        XMLObjectSupport.unmarshallFromInputStream(
            XMLObjectProviderRegistrySupport.getParserPool(),
            new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    return (LogoutResponse) parsed;
  }

  private static Response parseResponse(String encoded) throws Exception {
    byte[] xml = Base64.getDecoder().decode(encoded);
    XMLObject parsed =
        XMLObjectSupport.unmarshallFromInputStream(
            XMLObjectProviderRegistrySupport.getParserPool(), new ByteArrayInputStream(xml));
    return (Response) parsed;
  }

  private static String inflate(String encoded) throws Exception {
    byte[] compressed = Base64.getDecoder().decode(encoded);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (InflaterInputStream inflater =
        new InflaterInputStream(new ByteArrayInputStream(compressed), new Inflater(true))) {
      out.write(inflater.readAllBytes());
    }
    return out.toString(StandardCharsets.UTF_8);
  }

  private static String hiddenInput(String html, String name) {
    Matcher matcher =
        Pattern.compile("name=\"" + name + "\" value=\"([^\"]*)\"").matcher(html);
    assertThat(matcher.find()).isTrue();
    return matcher.group(1);
  }

  private static MockHttpServletRequest signedRequest(String url, String requestUri) {
    URI uri = URI.create(url);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", requestUri);
    request.setQueryString(uri.getRawQuery());
    parseParameters(uri.getRawQuery())
        .forEach(request::setParameter);
    return request;
  }

  private static Map<String, String> parseParameters(String rawQuery) {
    Map<String, String> params = new java.util.HashMap<>();
    for (String part : rawQuery.split("&")) {
      int index = part.indexOf('=');
      String key = URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8);
      String value = URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8);
      params.put(key, value);
    }
    return params;
  }

  private static BasicX509Credential spSigningCredential() throws Exception {
    return new BasicX509Credential(
        CertUtils.loadCertFromString(spSigningCert), spSigningKeys.getPrivateKey());
  }

  private static BasicX509Credential idpCredential() throws Exception {
    return new BasicX509Credential(CertUtils.loadCertFromString(idpCert));
  }

  private static String certificate(RsaUtils.RsaResult keys, String cn) throws Exception {
    X500Principal principal =
        CertUtils.buildX500Principal(cn, "BrainID", "Jinan", "Shandong", "CN", "Identity");
    Date now = new Date();
    return CertUtils.getCertificate(
        principal,
        principal,
        BigInteger.valueOf(System.currentTimeMillis()),
        now,
        new Date(now.getTime() + 86_400_000L),
        keys.getPublicKey(),
        keys.getPrivateKey());
  }

  private static SamlProtocolConfig config() {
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
        .spSigningCertificate(spSigningCert)
        .requireSignedRequests(true)
        .encryptAssertion(true)
        .spEncryptionCertificate(spEncryptionCert)
        .nameIdFormat(SamlNameIdFormat.UNSPECIFIED)
        .nameIdValueType(SamlNameIdValueType.USERNAME)
        .assertionTimeToLive(java.time.Duration.ofMinutes(5))
        .signAssertion(true)
        .signingCertificate(idpCert)
        .signingPrivateKey(idpPrivateKey)
        .configured(true)
        .build();
  }

  private static ApplicationContext context() {
    SamlProtocolConfig value = config;
    return new ApplicationContext() {
      @Override
      public String getAppId() {
        return value.getAppId();
      }

      @Override
      public String getClientId() {
        return value.getClientId();
      }

      @Override
      public String getAppCode() {
        return value.getAppCode();
      }

      @Override
      public String getAppTemplate() {
        return value.getAppTemplate();
      }

      @Override
      public Map<String, Object> getConfig() {
        return Map.of(SamlProtocolConfig.class.getName(), value);
      }
    };
  }

  private static UserDetails user() {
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
}
