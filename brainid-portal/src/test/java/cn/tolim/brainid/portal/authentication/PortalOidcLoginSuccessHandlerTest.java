package cn.tolim.brainid.portal.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.protocol.saml.OpenSamlRuntime;
import cn.tolim.brainid.protocol.saml.SamlRedirectBinding;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.security.savedredirect.HttpSessionRedirectCache;
import cn.tolim.brainid.support.security.savedredirect.RedirectCache;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.CertUtils;
import cn.tolim.brainid.support.util.RsaUtils;
import java.math.BigInteger;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.crypto.XMLSigningUtil;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

class PortalOidcLoginSuccessHandlerTest {

  private static final String API = BrainIdConstants.API_PATH;

  @AfterEach
  void cleanup() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void resumesSavedGetRequestAfterLogin() throws Exception {
    PortalOidcLoginSuccessHandler handler = handler();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", API + "/authorize/cas/app-code/login");
    request.setParameter("service", "https://app.example.com/cas");
    new HttpSessionRedirectCache()
        .saveRedirect(request, new MockHttpServletResponse(), RedirectCache.RedirectType.REQUEST);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(request, response, authentication("user-id"));

    assertThat(response.getRedirectedUrl())
        .startsWith(API + "/authorize/cas/app-code/login")
        .contains("service=https://app.example.com/cas");
  }

  @Test
  void replaysSavedSamlQueryVerbatimSoSignatureStillVerifies() throws Exception {
    OpenSamlRuntime.ensureInitialized();
    RsaUtils.RsaResult keys = RsaUtils.getKeys(2048);
    X500Principal principal =
        CertUtils.buildX500Principal("sp", "SP", "Jinan", "Shandong", "CN", "Identity");
    Date now = new Date();
    String certPem =
        CertUtils.getCertificate(
            principal,
            principal,
            BigInteger.valueOf(System.currentTimeMillis()),
            now,
            new Date(now.getTime() + 86_400_000L),
            keys.getPublicKey(),
            keys.getPrivateKey());
    BasicX509Credential credential =
        new BasicX509Credential(CertUtils.loadCertFromString(certPem), keys.getPrivateKey());
    String xml =
        "<saml2p:AuthnRequest xmlns:saml2p=\"urn:oasis:names:tc:SAML:2.0:protocol\""
            + " xmlns:saml2=\"urn:oasis:names:tc:SAML:2.0:assertion\" ID=\"_req-replay\""
            + " Version=\"2.0\" IssueInstant=\"2026-12-19T00:00:00Z\">"
            + "<saml2:Issuer>https://sp.example.com</saml2:Issuer></saml2p:AuthnRequest>";
    String ssoUrl = "https://portal.example.com" + API + "/authorize/saml/app-code/sso";
    String signedUrl =
        SamlRedirectBinding.encodeSignedRedirect(
            ssoUrl, "SAMLRequest", xml, "relay /+", credential);
    String rawQuery = URI.create(signedUrl).getRawQuery();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", API + "/authorize/saml/app-code/sso");
    request.setQueryString(rawQuery);
    for (String part : rawQuery.split("&")) {
      int index = part.indexOf('=');
      request.setParameter(
          URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8),
          URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8));
    }
    new HttpSessionRedirectCache()
        .saveRedirect(request, new MockHttpServletResponse(), RedirectCache.RedirectType.REQUEST);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler().onAuthenticationSuccess(request, response, authentication("user-id"));

    String redirect = response.getRedirectedUrl();
    assertThat(redirect).endsWith("?" + rawQuery);
    String replayQuery = redirect.substring(redirect.indexOf('?') + 1);
    Map<String, String> params = new java.util.HashMap<>();
    for (String part : replayQuery.split("&")) {
      int index = part.indexOf('=');
      params.put(
          URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8),
          URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8));
    }
    String signedContent = replayQuery.substring(0, replayQuery.indexOf("&Signature="));
    assertThat(
            XMLSigningUtil.verifyWithURI(
                credential,
                params.get("SigAlg"),
                Base64.getDecoder().decode(params.get("Signature")),
                signedContent.getBytes(StandardCharsets.UTF_8)))
        .isTrue();
  }

  @Test
  void replaysSavedPostRequestAsAutoSubmitForm() throws Exception {
    PortalOidcLoginSuccessHandler handler = handler();
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", API + "/authorize/saml/app-code/sso");
    request.setParameter("SAMLRequest", "abc+def");
    request.setParameter("RelayState", "relay-1");
    new HttpSessionRedirectCache()
        .saveRedirect(request, new MockHttpServletResponse(), RedirectCache.RedirectType.REQUEST);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(request, response, authentication("user-id"));

    assertThat(response.getContentAsString())
        .contains("method=\"post\"")
        .contains("action=\"" + API + "/authorize/saml/app-code/sso\"")
        .contains("name=\"SAMLRequest\"")
        .contains("value=\"abc+def\"")
        .contains("name=\"RelayState\"")
        .contains("document.getElementById('resumeForm').submit()");
  }

  @Test
  void redirectsDeniedLoginThroughLogoutToForbiddenPage() throws Exception {
    UserService userService = mock(UserService.class);
    when(userService.getUserDetails("user-id")).thenReturn(null);
    PortalOidcLoginSuccessHandler handler =
        new PortalOidcLoginSuccessHandler(
            userService,
            mock(UserRepository.class),
            mock(AuditEventPublish.class),
            mock(WebAuthenticationDetailsSource.class),
            mock(RedisOidcSessionRegistry.class),
            "https://sso.example.com",
            "https://portal.example.com/403");
    OidcUser oidcUser = mock(OidcUser.class);
    when(oidcUser.getSubject()).thenReturn("user-id");
    OidcIdToken idToken = mock(OidcIdToken.class);
    when(idToken.getTokenValue()).thenReturn("id-token");
    when(oidcUser.getIdToken()).thenReturn(idToken);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = (MockHttpSession) request.getSession();
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(
        request,
        response,
        UsernamePasswordAuthenticationToken.authenticated(oidcUser, null, List.of()));

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl())
        .startsWith("https://sso.example.com/connect/logout?")
        .contains("id_token_hint=id-token")
        .contains("client_id=portal")
        .contains("post_logout_redirect_uri=https://portal.example.com/403");
    assertThat(session.isInvalid()).isTrue();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void rekeysTheOidcSessionMappingAfterSessionIdChanges() throws Exception {
    RedisOidcSessionRegistry oidcSessionRegistry = mock(RedisOidcSessionRegistry.class);
    PortalOidcLoginSuccessHandler handler = handler(oidcSessionRegistry);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = (MockHttpSession) request.getSession();
    String previousSessionId = session.getId();
    request.setRequestedSessionId(previousSessionId);
    session.changeSessionId();
    String currentSessionId = session.getId();
    assertThat(currentSessionId).isNotEqualTo(previousSessionId);

    handler.onAuthenticationSuccess(
        request, new MockHttpServletResponse(), authentication("user-id"));

    verify(oidcSessionRegistry).rekeySession(previousSessionId, currentSessionId);
  }

  private PortalOidcLoginSuccessHandler handler() {
    return handler(mock(RedisOidcSessionRegistry.class));
  }

  private PortalOidcLoginSuccessHandler handler(
      RedisOidcSessionRegistry oidcSessionRegistry) {
    UserService userService = mock(UserService.class);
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
    when(userService.getUserDetails("user-id")).thenReturn(user);
    WebAuthenticationDetailsSource detailsSource = mock(WebAuthenticationDetailsSource.class);
    GeoLocation geoLocation = mock(GeoLocation.class);
    when(geoLocation.getIp()).thenReturn("127.0.0.1");
    when(detailsSource.buildDetails(any()))
        .thenReturn(
            new WebAuthenticationDetails(
                "127.0.0.1",
                "session-id",
                null,
                geoLocation,
                new AuthenticationProvider("oidc", "OIDC"),
                LocalDateTime.now()));
    return new PortalOidcLoginSuccessHandler(
        userService,
        mock(UserRepository.class),
        mock(AuditEventPublish.class),
        detailsSource,
        oidcSessionRegistry,
        "https://sso.example.com",
        "https://portal.example.com/403");
  }

  private UsernamePasswordAuthenticationToken authentication(String subject) {
    OidcUser oidcUser = mock(OidcUser.class);
    when(oidcUser.getSubject()).thenReturn(subject);
    return UsernamePasswordAuthenticationToken.authenticated(oidcUser, null, List.of());
  }
}
