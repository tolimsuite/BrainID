package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.audit.event.type.EventType.LOGIN_UC;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.BIND_AFTER_AUTH;
import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.BIND_REDIRECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.auth.mfa.MfaChallengeService;
import cn.tolim.brainid.auth.mfa.MfaCompletion;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

class SsoAuthenticationSuccessHandlerTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final AuditEventPublish auditEventPublish = mock(AuditEventPublish.class);
  private final AuthenticationPolicyEvaluator policyEvaluator =
      mock(AuthenticationPolicyEvaluator.class);
  private final MfaChallengeService mfaChallengeService = mock(MfaChallengeService.class);
  private final RememberMeServices rememberMeServices = mock(RememberMeServices.class);
  private final SsoAuthenticationSuccessHandler handler =
      new SsoAuthenticationSuccessHandler(
          userRepository,
          auditEventPublish,
          ".example.com",
          policyEvaluator,
          mfaChallengeService,
          rememberMeServices);

  private MockHttpServletRequest request;
  private MockHttpServletResponse response;
  private UsernamePasswordAuthenticationToken authentication;
  private UserDetails principal;

  @BeforeEach
  void setUp() {
    request = new MockHttpServletRequest("POST", "/apis/brainid.tolim.cn/v1/login");
    request.addHeader("Accept", "application/json");
    request.setParameter("remember-me", "true");
    response = new MockHttpServletResponse();
    principal =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities());
    WebAuthenticationDetails details =
        new WebAuthenticationDetails(
            request,
            new UserAgent(),
            GeoLocation.builder().ip("127.0.0.1").provinceCode("220000").build());
    authentication.setDetails(details);

    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    HttpSession session = request.getSession(true);
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    SecurityContextHolder.setContext(context);
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void clearsThePersistedAuthenticationAndCreatesAnMfaChallengeWhenRequired() throws Exception {
    when(policyEvaluator.evaluate(eq("user-1"), any(), any())).thenReturn(
        AuthenticationPolicyDecision.allowWithMfa("policy-1"));

    handler.onAuthenticationSuccess(request, response, authentication);

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("require_mfa");
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
        .isNull();
    verify(mfaChallengeService).startChallenge(request, authentication, true);
    verify(rememberMeServices).loginFail(request, response);
    verify(userRepository, never()).updateAuthSucceedInfo(anyString(), anyString(), any());
    verify(auditEventPublish, never())
        .publish(eq(LOGIN_UC), same(authentication), eq(EventStatus.SUCCESS), anyList());
  }

  @Test
  void deniesSignInWhenAPolicyMatchesWithoutCompletingOrPersistingAuthentication() throws Exception {
    when(policyEvaluator.evaluate(eq("user-1"), any(), any()))
        .thenReturn(AuthenticationPolicyDecision.deny("deny-policy"));

    handler.onAuthenticationSuccess(request, response, authentication);

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
        .isNull();
    verify(mfaChallengeService, never()).startChallenge(any(), any(), eq(true));
    verify(userRepository, never()).updateAuthSucceedInfo(anyString(), anyString(), any());
    verify(auditEventPublish)
        .publish(eq(LOGIN_UC), same(authentication), eq(EventStatus.FAIL), anyList());
  }

  @Test
  void clearsThePersistedAuthenticationIfPolicyEvaluationFails() {
    when(policyEvaluator.evaluate(eq("user-1"), any(), any()))
        .thenThrow(new IllegalStateException("policy storage unavailable"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> handler.onAuthenticationSuccess(request, response, authentication))
        .isInstanceOf(IllegalStateException.class);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
        .isNull();
    verify(mfaChallengeService, never()).startChallenge(any(), any(), anyBoolean());
  }

  @Test
  void clearsThePersistedAuthenticationBeforeStartingAnMfaChallenge() throws Exception {
    when(policyEvaluator.evaluate(eq("user-1"), any(), any()))
        .thenReturn(AuthenticationPolicyDecision.allowWithMfa("policy-1"));
    when(mfaChallengeService.startChallenge(same(request), same(authentication), eq(true)))
        .thenThrow(new IllegalStateException("challenge store unavailable"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> handler.onAuthenticationSuccess(request, response, authentication))
        .isInstanceOf(IllegalStateException.class);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
        .isNull();
  }

  @Test
  void skipsPolicyWhenAnAlreadyAuthenticatedUserBindsAnIdentityProvider() throws Exception {
    request.getSession(false).setAttribute(BIND_AFTER_AUTH, true);
    request.getSession(false).setAttribute(BIND_REDIRECT, true);
    request.removeHeader("Accept");
    request.addHeader("Accept", "text/html");

    handler.onAuthenticationSuccess(request, response, authentication);

    verify(policyEvaluator, never()).evaluate(anyString(), any(), any());
    verify(mfaChallengeService, never()).startChallenge(any(), any(), eq(false));
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(authentication);
    assertThat(request.getSession(false).getAttribute(BIND_AFTER_AUTH)).isNull();
    assertThat(request.getSession(false).getAttribute(BIND_REDIRECT)).isNull();
    assertThat(response.getContentAsString()).contains("window.opener.postMessage");
  }

  @Test
  void returnsAPolicyDenialToAnIdpPopupThroughItsPostMessageResponse() throws Exception {
    request.getSession(false).setAttribute(BIND_REDIRECT, true);
    request.removeHeader("Accept");
    request.addHeader("Accept", "text/html");
    when(policyEvaluator.evaluate(eq("user-1"), any(), any()))
        .thenReturn(AuthenticationPolicyDecision.deny("deny-policy"));

    handler.onAuthenticationSuccess(request, response, authentication);

    assertThat(response.getContentAsString()).contains("window.opener.postMessage");
    assertThat(response.getContentAsString()).contains("login_denied");
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThat(request.getSession(false).getAttribute(BIND_REDIRECT)).isNull();
  }

  @Test
  void consumesTheIdpPopupMarkerWhenCompletingMfaOverXhr() throws Exception {
    request.getSession(false).setAttribute(BIND_REDIRECT, true);

    handler.completeMfaAuthentication(
        request, response, new MfaCompletion(authentication, false));

    assertThat(request.getSession(false).getAttribute(BIND_REDIRECT)).isNull();
    assertThat(response.getStatus()).isEqualTo(200);
  }

  @Test
  void completesTheOriginalAuthenticationAfterMfaWithoutReevaluatingThePolicy() throws Exception {
    handler.completeMfaAuthentication(
        request, response, new MfaCompletion(authentication, true));

    verify(policyEvaluator, never()).evaluate(anyString(), any(), any());
    verify(rememberMeServices).loginSuccess(any(), same(response), same(authentication));
    verify(userRepository)
        .updateAuthSucceedInfo("user-1", "127.0.0.1", ((WebAuthenticationDetails) authentication.getDetails()).getAuthenticationTime());
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(authentication);
    assertThat(
            request
                .getSession(false)
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
        .isNotNull();
  }
}
