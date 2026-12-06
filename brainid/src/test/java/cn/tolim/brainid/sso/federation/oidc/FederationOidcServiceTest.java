package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.util.MultiValueMap;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FederationOidcServiceTest {

    private static final String CALLBACK_PATH = ApiVersion.PREFIX
            + "/sign/federation/oidc/idp-1/callback";
    private static final String CALLBACK_URI = "http://localhost" + CALLBACK_PATH;
    private static final String UC_URI = "https://uc.example.test";

    private FederationOidcIdpRepository idpRepository;

    private RecordingMomentaryService momentaryService;

    private FederationOidcStateStore stateStore;

    private FederationOidcClient client;

    private OidcIdTokenVerifier idTokenVerifier;

    private FederatedUserProvisioner provisioner;

    private NormalAuthenticationProvider authenticationProvider;

    private LoginCompletionService completionService;

    private AuthTokenService authTokenService;

    private ApplicationConfig applicationConfig;

    private FederationOidcService service;

    private FederationOidcIdp idp;

    @BeforeEach
    void setUp() {
        idpRepository = mock(FederationOidcIdpRepository.class);
        momentaryService = new RecordingMomentaryService();
        stateStore = new FederationOidcStateStore(momentaryService);
        client = mock(FederationOidcClient.class);
        idTokenVerifier = mock(OidcIdTokenVerifier.class);
        provisioner = mock(FederatedUserProvisioner.class);
        authenticationProvider = mock(NormalAuthenticationProvider.class);
        completionService = mock(LoginCompletionService.class);
        authTokenService = mock(AuthTokenService.class);
        applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getFrontendUri()).thenReturn("https://frontend.example");
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class),
                any(UserInfo.class))).thenReturn(authentication());
        service = new FederationOidcService(idpRepository, stateStore, client, idTokenVerifier,
                provisioner, authenticationProvider, completionService, authTokenService,
                applicationConfig, UC_URI);
        idp = new FederationOidcIdp("idp-1", "inst-1", "https://idp.example.test", "client-1",
                "client-secret", "openid profile email",
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                "https://idp.example.test/userinfo", "https://idp.example.test/jwks", null,
                true);
    }

    @AfterEach
    void clearRequestAttributes() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void buildsAnAuthorizationRequestAndStoresStateNonceAndPkce() {
        when(idpRepository.findActive("inst-1", "idp-1")).thenReturn(Optional.of(idp));

        URI target = service.authorize("idp-1", institutionRequest("inst-1"));

        MultiValueMap<String, String> query =
                UriComponentsBuilder.fromUri(target).build().getQueryParams();
        assertThat(target.getScheme()).isEqualTo("https");
        assertThat(target.getHost()).isEqualTo("idp.example.test");
        assertThat(target.getPath()).isEqualTo("/authorize");
        assertThat(query.getFirst("response_type")).isEqualTo("code");
        assertThat(query.getFirst("client_id")).isEqualTo("client-1");
        assertThat(query.getFirst("redirect_uri")).isEqualTo(CALLBACK_URI);
        assertThat(UriUtils.decode(query.getFirst("scope"), StandardCharsets.UTF_8))
                .isEqualTo("openid profile email");
        assertThat(query.getFirst("code_challenge_method")).isEqualTo("S256");
        assertThat(query.getFirst("nonce")).isNotBlank();
        assertThat(query.getFirst("state")).isNotBlank();
        verify(idpRepository).findActive("inst-1", "idp-1");

        FederationOidcPending pending = (FederationOidcPending) momentaryService.get(
                "federation_oidc", query.getFirst("state"));
        assertThat(pending.idpId()).isEqualTo("idp-1");
        assertThat(pending.instId()).isEqualTo("inst-1");
        assertThat(pending.nonce()).isEqualTo(query.getFirst("nonce"));
        assertThat(pending.redirectUri()).isEqualTo(CALLBACK_URI);
        assertThat(query.getFirst("code_challenge")).isEqualTo(pkceChallenge(
                pending.codeVerifier()));
        assertThat(pending.codeVerifier()).isNotEqualTo(query.getFirst("code_challenge"));
    }

    @Test
    void refusesAuthorizeWhenTheSignInDomainHasNoInstitution() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThatThrownBy(() -> service.authorize("idp-1", request))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_IDP_NOT_FOUND"));
        verifyNoInteractions(idpRepository);
    }

    @Test
    void refusesAuthorizeForAnUnknownProvider() {
        when(idpRepository.findActive("inst-1", "idp-9")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.authorize("idp-9", institutionRequest("inst-1")))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_IDP_NOT_FOUND"));
    }

    @Test
    void rejectsAnUnknownStateWithoutContactingTheProvider() {
        assertThatThrownBy(() -> service.callback("idp-1", "code-1", "unknown", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_STATE_INVALID"));
        verify(idpRepository, never()).findActive(anyString(), anyString());
        verifyNoInteractions(client, idTokenVerifier, provisioner, authenticationProvider);
    }

    @Test
    void rejectsAStateIssuedForAnotherProvider() {
        stateStore.save("state-1", pending());

        assertThatThrownBy(() -> service.callback("idp-2", "code-1", "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_STATE_INVALID"));
        verifyNoInteractions(client, provisioner, authenticationProvider);
    }

    @Test
    void consumesTheStateBeforeRejectingAProviderError() {
        stateStore.save("state-1", pending());

        assertThatThrownBy(() -> service.callback("idp-1", null, "state-1", "access_denied",
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_FEDERATION_REJECTED"));
        assertThat(momentaryService.get("federation_oidc", "state-1")).isNull();
        assertThatThrownBy(() -> service.callback("idp-1", "code-1", "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_STATE_INVALID"));
    }

    @Test
    void rejectsACallbackWithoutAnAuthorizationCode() {
        stateStore.save("state-1", pending());

        assertThatThrownBy(() -> service.callback("idp-1", null, "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_CODE_MISSING"));
        verifyNoInteractions(client, provisioner, authenticationProvider);
    }

    @Test
    void redirectsToTheUcAfterASuccessfulLogin() {
        givenSuccessfulUpstream();
        UserInfo user = user();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user);

        URI target = service.callback("idp-1", "code-1", "state-1", null, callbackRequest());

        assertThat(target).isEqualTo(URI.create(UC_URI));
        verify(client).exchangeCode(idp, "code-1", CALLBACK_URI);
        verify(idTokenVerifier).verify(idp, "id-token-1", "nonce-1", "{}");
        ArgumentCaptor<LoginCredential> credential =
                ArgumentCaptor.forClass(LoginCredential.class);
        verify(authenticationProvider).createOnlineTicket(credential.capture(), eq(user));
        assertThat(credential.getValue().getUsername()).isEqualTo("alice");
        assertThat(credential.getValue().getAuthType())
                .isEqualTo(AbstractAuthenticationProvider.AuthType.TRUSTED);
        assertThat(credential.getValue().isRequireMfa()).isTrue();
        verify(completionService).enforceRisk(user);
        verify(completionService).recordLogin(user, authentication(), ConstsLoginType.JWT,
                "oidc_federation");
        verifyNoInteractions(authTokenService);
    }

    @Test
    void redirectsThroughTheLoginPageWhenTheTicketIsPendingTwoFactor() {
        givenSuccessfulUpstream();
        UserInfo user = user();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user);
        SignPrincipal principal = new SignPrincipal(user);
        principal.setTwoFactor(1);
        UsernamePasswordAuthenticationToken pending = new UsernamePasswordAuthenticationToken(
                principal, "PASSWORD");
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(pending);
        when(authTokenService.genAuthJwt(pending))
                .thenReturn(new AuthJwt("step-up-token", pending, 1800, "refresh-token"));

        URI target = service.callback("idp-1", "code-1", "state-1", null, callbackRequest());

        assertThat(target.getScheme()).isEqualTo("https");
        assertThat(target.getHost()).isEqualTo("frontend.example");
        assertThat(target.getPath()).isEqualTo("/login/mfa");
        MultiValueMap<String, String> query =
                UriComponentsBuilder.fromUri(target).build().getQueryParams();
        assertThat(query.getFirst("stepUpToken")).isEqualTo("step-up-token");
        assertThat(query.getFirst("stepUpTwoFactor")).isEqualTo("1");
        assertThat(query.getFirst("redirect")).isEqualTo("https%3A%2F%2Fuc.example.test");
        assertThat(UriUtils.decode(query.getFirst("redirect"), StandardCharsets.UTF_8))
                .isEqualTo(UC_URI);
        verify(authTokenService).genAuthJwt(pending);
        verify(completionService).recordLogin(user, pending, ConstsLoginType.JWT,
                "oidc_federation");
    }

    @Test
    void recordsTheLoginOnlyAfterTheTicketIsIssued() {
        givenSuccessfulUpstream();
        UserInfo user = user();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user);

        service.callback("idp-1", "code-1", "state-1", null, callbackRequest());

        InOrder order = inOrder(completionService, authenticationProvider);
        order.verify(completionService).enforceRisk(user);
        order.verify(authenticationProvider).createOnlineTicket(any(LoginCredential.class),
                eq(user));
        order.verify(completionService).recordLogin(user, authentication(), ConstsLoginType.JWT,
                "oidc_federation");
    }

    @Test
    void refusesToEstablishASessionWhenRiskBlocksTheSignIn() {
        givenSuccessfulUpstream();
        UserInfo user = user();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user);
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(completionService).enforceRisk(user);

        assertThatThrownBy(() -> service.callback("idp-1", "code-1", "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("RISK_BLOCKED"));
        verifyNoInteractions(authenticationProvider);
        verify(completionService, never()).recordLogin(any(), any(), any(), any());
    }

    @Test
    void mergesProfileClaimsFromTheUserInfoEndpoint() {
        givenSuccessfulUpstream();
        when(client.fetchUserInfo(idp, "access-1"))
                .thenReturn(Map.of("sub", "subject-1", "email", "alice@example.test"));
        UserInfo user = user();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user);

        service.callback("idp-1", "code-1", "state-1", null, callbackRequest());

        verify(provisioner).resolve(idp,
                Map.of("sub", "subject-1", "email", "alice@example.test"));
    }

    @Test
    void rejectsAProfileThatDoesNotMatchTheIdentityToken() {
        givenSuccessfulUpstream();
        when(client.fetchUserInfo(idp, "access-1"))
                .thenReturn(Map.of("sub", "subject-2"));

        assertThatThrownBy(() -> service.callback("idp-1", "code-1", "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_USERINFO_INVALID"));
        verify(provisioner, never()).resolve(eq(idp), anyMap());
        verifyNoInteractions(authenticationProvider, completionService);
    }

    @Test
    void refusesToCreateASessionWhenProvisioningIsRejected() {
        givenSuccessfulUpstream();
        when(provisioner.resolve(eq(idp), anyMap()))
                .thenThrow(new ValidationException("OIDC_USER_NOT_PROVISIONED",
                        "No BrainID account matches the federated identity"));

        assertThatThrownBy(() -> service.callback("idp-1", "code-1", "state-1", null,
                callbackRequest()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_USER_NOT_PROVISIONED"));
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void fallsBackToTheRequestOriginWhenNoUcUriIsConfigured() {
        FederationOidcService localService = new FederationOidcService(idpRepository, stateStore,
                client, idTokenVerifier, provisioner, authenticationProvider, completionService,
                authTokenService, applicationConfig, "");
        givenSuccessfulUpstream();
        when(provisioner.resolve(eq(idp), anyMap())).thenReturn(user());

        URI target = localService.callback("idp-1", "code-1", "state-1", null,
                callbackRequest());

        assertThat(target).isEqualTo(URI.create("http://localhost"));
    }

    private void givenSuccessfulUpstream() {
        stateStore.save("state-1", pending());
        when(idpRepository.findActive("inst-1", "idp-1")).thenReturn(Optional.of(idp));
        when(client.exchangeCode(idp, "code-1", CALLBACK_URI))
                .thenReturn(new FederationOidcClient.TokenResponse("access-1", "id-token-1"));
        when(client.fetchJwks("https://idp.example.test/jwks")).thenReturn("{}");
        when(idTokenVerifier.verify(idp, "id-token-1", "nonce-1", "{}"))
                .thenReturn(Map.of("sub", "subject-1"));
    }

    private static FederationOidcPending pending() {
        return new FederationOidcPending("idp-1", "inst-1", "nonce-1", "verifier-1",
                CALLBACK_URI);
    }

    private static UsernamePasswordAuthenticationToken authentication() {
        return new UsernamePasswordAuthenticationToken("alice", "PASSWORD");
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }

    private static MockHttpServletRequest institutionRequest(String instId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/brainid");
        request.setRequestURI("/brainid" + CALLBACK_PATH);
        Institutions institution = new Institutions();
        institution.setId(instId);
        request.getSession().setAttribute(WebConstants.CURRENT_INST, institution);
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));
        return request;
    }

    private static MockHttpServletRequest callbackRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/brainid");
        request.setRequestURI("/brainid" + CALLBACK_PATH);
        return request;
    }

    private static String pkceChallenge(String codeVerifier) {
        byte[] digest = CryptoFacade.digest("SHA-256",
                codeVerifier.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static final class RecordingMomentaryService implements MomentaryService {

        private final Map<String, Object> values = new HashMap<>();

        @Override
        public void put(String sessionId, String name, Object value) {
            values.put(key(sessionId, name), value);
        }

        @Override
        public Object get(String sessionId, String name) {
            return values.get(key(sessionId, name));
        }

        @Override
        public Object remove(String sessionId, String name) {
            return values.remove(key(sessionId, name));
        }

        private static String key(String sessionId, String name) {
            return sessionId + ":" + name;
        }
    }
}