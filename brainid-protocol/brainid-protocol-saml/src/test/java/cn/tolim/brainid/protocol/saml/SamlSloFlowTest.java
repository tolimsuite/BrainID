package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.Version;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opensaml.security.x509.BasicX509Credential;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UrlPathHelper;
import org.springframework.mock.web.MockHttpServletResponse;
import org.mockito.Mockito;

class SamlSloFlowTest {

  private static final String PORTAL_API =
      "https://portal.example.com/apis/brainid.tolim.cn/"
          + Version.getVersion()
          + "/authorize/saml/app-code";
  private static final String API_PATH =
      "/apis/brainid.tolim.cn/" + Version.getVersion() + "/authorize/saml/app-code";

  private static RsaUtils.RsaResult spKeys;
  private static String spCertPem;
  private static String idpCertPem;
  private static String idpPrivateKeyPem;

  @BeforeAll
  static void setup() throws Exception {
    RsaUtils.RsaResult idpKeys = RsaUtils.getKeys(2048);
    spKeys = RsaUtils.getKeys(2048);
    idpPrivateKeyPem = CertUtils.encodePem(idpKeys.getPrivateKey());
    idpCertPem = certificate(idpKeys, "idp");
    spCertPem = certificate(spKeys, "sp");
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    ApplicationContext applicationContext = Mockito.mock(ApplicationContext.class);
    Mockito.when(applicationContext.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
    OpenSamlRuntime.ensureInitialized();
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

  @Test
  void decodesSignedLogoutRequestFromSp() throws Exception {
    String xml =
        "<saml2p:LogoutRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\"_logout1\""
            + " Version=\"2.0\" IssueInstant=\""
            + DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            + "\" Destination=\""
            + PORTAL_API
            + "/slo\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer>"
            + "<saml2:NameID>alice</saml2:NameID></saml2p:LogoutRequest>";
    String redirect =
        SamlRedirectBinding.encodeSignedRedirect(
            "https://portal.example.com/slo",
            "SAMLRequest",
            xml,
            "relay-1",
            spCredential());
    MockHttpServletRequest request = redirectRequest(redirect);

    SamlLogoutMessageDecoder decoder = new SamlLogoutMessageDecoder(new InMemorySamlReplayCache());
    SamlLogoutRequest logoutRequest = decoder.decodeLogoutRequest(request, config());

    assertThat(logoutRequest.id()).isEqualTo("_logout1");
    assertThat(logoutRequest.issuer()).isEqualTo("https://sp.example.com");
    assertThat(logoutRequest.relayState()).isEqualTo("relay-1");
    assertThatThrownBy(() -> decoder.decodeLogoutRequest(request, config()))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("REPLAYED_REQUEST");
  }

  @Test
  void generatesLogoutRequestAndResponse() throws Exception {
    SamlLogoutMessageGenerator generator = new SamlLogoutMessageGenerator();
    String logoutRequest = generator.generateLogoutRequest(config(), user());
    assertThat(logoutRequest).contains("LogoutRequest").contains("https://sp.example.com/slo").contains(">alice<");
    String logoutResponse = generator.generateLogoutResponse(config(), "_logout1");
    assertThat(logoutResponse)
        .contains("LogoutResponse")
        .contains("InResponseTo=\"_logout1\"")
        .contains("https://sp.example.com/slo");
  }

  private MockHttpServletRequest redirectRequest(String redirectUrl) {
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", API_PATH + "/slo");
    String query = java.net.URI.create(redirectUrl).getRawQuery();
    request.setQueryString(query);
    Map<String, String> params = new HashMap<>();
    String[] parts = query.split("&");
    for (String part : parts) {
      int index = part.indexOf('=');
      String key = java.net.URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8);
      String value = java.net.URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8);
      params.put(key, value);
      request.setParameter(key, value);
    }
    return request;
  }

  private BasicX509Credential spCredential() throws Exception {
    return new BasicX509Credential(CertUtils.loadCertFromString(spCertPem), spKeys.getPrivateKey());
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
        .nameIdFormat(cn.tolim.brainid.communal.enums.app.SamlNameIdFormat.UNSPECIFIED)
        .nameIdValueType(cn.tolim.brainid.communal.enums.app.SamlNameIdValueType.USERNAME)
        .signingCertificate(idpCertPem)
        .signingPrivateKey(idpPrivateKeyPem)
        .configured(true)
        .build();
  }

  private UserDetails user() {
    return new UserDetails(
        "user-id", "alice", "", null, true, true, true, true, AuthorityUtils.NO_AUTHORITIES);
  }
}
