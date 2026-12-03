package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizationApplicationServiceTest {

    private ResourceServerTokenServices tokenServices;
    private LoginService loginService;
    private SessionManager sessionManager;
    private AuthorizationDecisionService decisionService;
    private AuthorizationDecisionTelemetry decisionTelemetry;
    private AuthorizationApplicationService service;
    private UserInfo user;

    @BeforeEach
    void setUp() {
        tokenServices = mock(ResourceServerTokenServices.class);
        loginService = mock(LoginService.class);
        sessionManager = mock(SessionManager.class);
        decisionService = mock(AuthorizationDecisionService.class);
        decisionTelemetry = mock(AuthorizationDecisionTelemetry.class);
        service = new AuthorizationApplicationService(
                tokenServices, loginService, sessionManager, decisionService,
                decisionTelemetry, false);

        user = new UserInfo();
        user.setId("u-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setDepartmentId("d-1");
        user.setInstId("inst-1");
        user.setStatus(ConstsStatus.ACTIVE);
        when(loginService.findById("u-1")).thenReturn(user);
    }

    @Test
    void checkBuildsDecisionContextFromTokenClientAndUser() {
        when(tokenServices.loadAuthentication("good-token"))
                .thenReturn(authentication(true));
        when(decisionService.decide(any(), any())).thenAnswer(invocation -> {
            DecisionRequest request = invocation.getArgument(1);
            return result(request.mode(), request.requests().getFirst().code());
        });

        service.check("Bearer good-token", request(DecisionMode.ALL, false));

        ArgumentCaptor<cn.tolim.brainid.communal.data.authz.decision.DecisionContext> context =
                ArgumentCaptor.forClass(
                        cn.tolim.brainid.communal.data.authz.decision.DecisionContext.class);
        ArgumentCaptor<DecisionRequest> decisionRequest =
                ArgumentCaptor.forClass(DecisionRequest.class);
        verify(decisionService).decide(context.capture(), decisionRequest.capture());
        assertThat(context.getValue().appId()).isEqualTo("app-1");
        assertThat(context.getValue().instId()).isEqualTo("inst-1");
        assertThat(context.getValue().userId()).isEqualTo("u-1");
        assertThat(context.getValue().username()).isEqualTo("alice");
        assertThat(context.getValue().departmentId()).isEqualTo("d-1");
        assertThat(context.getValue().administrator()).isTrue();
        assertThat(decisionRequest.getValue().includeProvenance()).isFalse();
        assertThat(decisionRequest.getValue().requests().getFirst().code())
                .isEqualTo("api:order:read");
        verify(decisionTelemetry).record(any(), any(), any());
    }

    @Test
    void clientOnlyTokenIsRejectedWithSubjectRequired() {
        when(tokenServices.loadAuthentication("client-token"))
                .thenReturn(authentication(false));

        assertThatThrownBy(() -> service.check(
                "Bearer client-token", request(DecisionMode.ALL, false)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SUBJECT_REQUIRED"));
    }

    @Test
    void terminatedSessionIsRejectedWithSessionTerminated() {
        AuthorizationApplicationService sessionCheckingService =
                new AuthorizationApplicationService(
                        tokenServices, loginService, sessionManager,
                        decisionService, decisionTelemetry, true);
        when(tokenServices.loadAuthentication("good-token"))
                .thenReturn(authentication(true));
        when(sessionManager.get("session-1")).thenReturn(null);

        assertThatThrownBy(() -> sessionCheckingService.check(
                "Bearer good-token", request(DecisionMode.ALL, false)))
                .isInstanceOf(SessionTerminatedException.class);
    }

    @Test
    void missingOrInvalidBearerTokenIsUnauthorized() {
        assertThatThrownBy(() -> service.check(null, request(DecisionMode.ALL, false)))
                .isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> service.check(
                "Basic abc", request(DecisionMode.ALL, false)))
                .isInstanceOf(BadCredentialsException.class);
        when(tokenServices.loadAuthentication("expired"))
                .thenThrow(new InvalidTokenException("expired"));
        assertThatThrownBy(() -> service.check(
                "Bearer expired", request(DecisionMode.ALL, false)))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void deniedDecisionIsReturnedAsTwoHundredContractAndAudited() {
        when(tokenServices.loadAuthentication("good-token"))
                .thenReturn(authentication(true));
        when(decisionService.decide(any(), any())).thenAnswer(invocation -> {
            DecisionRequest request = invocation.getArgument(1);
            DecisionResult allowed = result(
                    request.mode(), request.requests().getFirst().code());
            return new DecisionResult(
                    false,
                    allowed.mode(),
                    allowed.subject(),
                    allowed.application(),
                    List.of(new DecisionItemResult(
                            request.requests().getFirst().code(),
                            false,
                            List.of(cn.tolim.brainid.communal.data.authz.decision
                                    .DecisionReason.NOT_GRANTED),
                            List.of(),
                            null)),
                    allowed.version(),
                    allowed.evaluatedAt());
        });

        AuthorizationCheckResponse response = service.check(
                "Bearer good-token", request(DecisionMode.ALL, false));

        assertThat(response.allowed()).isFalse();
        assertThat(response.results()).singleElement().satisfies(item ->
                assertThat(item.reasons()).containsExactly(
                        cn.tolim.brainid.communal.data.authz.decision
                                .DecisionReason.NOT_GRANTED));
        verify(decisionTelemetry).record(any(), any(), any());
    }

    @Test
    void snapshotRejectsLimitOutsideAllowedRange() {
        assertThatThrownBy(() -> service.snapshot("Bearer good-token", 0))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("AUTHORIZATION_INPUT_INVALID"));
        assertThatThrownBy(() -> service.snapshot("Bearer good-token", 501))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("AUTHORIZATION_INPUT_INVALID"));
    }

    private AuthorizationCheckRequest request(DecisionMode mode, boolean provenance) {
        return new AuthorizationCheckRequest(
                mode,
                provenance,
                List.of(new AuthorizationItem("api:order:read", null)));
    }

    private OAuth2Authentication authentication(boolean withUser) {
        OAuth2Request oauthRequest = new OAuth2Request(
                Map.of(),
                "app-1",
                List.of(),
                true,
                Set.of(),
                Set.of(),
                null,
                Set.of(),
                null,
                null,
                Map.of());
        if (!withUser) {
            return new OAuth2Authentication(oauthRequest, null);
        }
        SignPrincipal principal = new SignPrincipal(user);
        principal.setSessionId("session-1");
        principal.setRoleAdministrators(true);
        UsernamePasswordAuthenticationToken userAuthentication =
                new UsernamePasswordAuthenticationToken(principal, "n/a", List.of());
        return new OAuth2Authentication(oauthRequest, userAuthentication);
    }

    private DecisionResult result(DecisionMode mode, String code) {
        return new DecisionResult(
                true,
                mode,
                new AuthorizationSubject(
                        "u-1", "alice", "Alice", "d-1", "inst-1", true, true),
                new AuthorizationApplication(
                        "app-1", "Portal", "inst-1",
                        AccessMode.RESTRICTED, DataDefault.NONE, 1),
                List.of(new DecisionItemResult(
                        code, true, List.of(), List.of(), null)),
                new DecisionVersion(2, 3),
                OffsetDateTime.now());
    }
}
