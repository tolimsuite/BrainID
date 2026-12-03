package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import cn.tolim.brainid.oauth.support.OAuthExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthorizationDecisionControllerTest {

    private ResourceServerTokenServices tokenServices;
    private AuthorizationDecisionService decisionService;
    private MockMvc mockMvc;
    private UserInfo user;

    @BeforeEach
    void setUp() {
        tokenServices = mock(ResourceServerTokenServices.class);
        LoginService loginService = mock(LoginService.class);
        SessionManager sessionManager = mock(SessionManager.class);
        decisionService = mock(AuthorizationDecisionService.class);
        AuthorizationApplicationService applicationService =
                new AuthorizationApplicationService(
                        tokenServices, loginService, sessionManager, decisionService,
                        mock(AuthorizationDecisionTelemetry.class), false);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AuthorizationDecisionController(applicationService))
                .setControllerAdvice(new OAuthExceptionHandler("https://docs.example.test/problems"))
                .addFilters(new AuthorizationRequestSizeFilter())
                .build();

        user = new UserInfo();
        user.setId("u-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setDepartmentId("d-1");
        user.setInstId("inst-1");
        user.setStatus(1);
        when(loginService.findById("u-1")).thenReturn(user);

        OAuth2Request oauthRequest = new OAuth2Request(
                Map.of(), "app-1", List.of(), true, Set.of(), Set.of(),
                null, Set.of(), null, null, Map.of());
        SignPrincipal principal = new SignPrincipal(user);
        principal.setSessionId("session-1");
        OAuth2Authentication authentication = new OAuth2Authentication(
                oauthRequest,
                new UsernamePasswordAuthenticationToken(principal, "n/a", List.of()));
        when(tokenServices.loadAuthentication("good-token")).thenReturn(authentication);
        when(decisionService.decide(any(), any()))
                .thenReturn(result(true, "api:order:read"));
    }

    @Test
    void permittedCheckReturnsOk() throws Exception {
        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.application.appId").value("app-1"))
                .andExpect(jsonPath("$.results[0].code").value("api:order:read"));
    }

    @Test
    void deniedCheckReturnsOkWithReason() throws Exception {
        when(decisionService.decide(any(), any()))
                .thenReturn(result(false, "api:order:refund"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:refund")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false))
                .andExpect(jsonPath("$.results[0].reasons[0]").value("NOT_GRANTED"));
    }

    @Test
    void missingBearerTokenIsUnauthorizedProblemDetail() throws Exception {
        mockMvc.perform(post(checkPath())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void invalidBearerTokenIsUnauthorizedProblemDetail() throws Exception {
        when(tokenServices.loadAuthentication("expired-token"))
                .thenThrow(new InvalidTokenException("expired"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer expired-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void clientOnlyTokenIsBadRequestSubjectRequired() throws Exception {
        OAuth2Request oauthRequest = new OAuth2Request(
                Map.of(), "app-1", List.of(), true, Set.of(), Set.of(),
                null, Set.of(), null, null, Map.of());
        when(tokenServices.loadAuthentication("client-token"))
                .thenReturn(new OAuth2Authentication(oauthRequest, null));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer client-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SUBJECT_REQUIRED"));
    }

    @Test
    void bodyAppIdIsRejectedAtAnyLevel() throws Exception {
        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"ALL","includeProvenance":false,
                                 "appId":"other-app","requests":[
                                  {"code":"api:order:read"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"ALL","includeProvenance":false,"requests":[
                                  {"code":"api:order:read","data":{
                                    "dataset":"order","action":"read","appId":"other-app"}}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));
    }

    @Test
    void invalidAndOversizedRequestsReturnBadRequest() throws Exception {
        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"ALL","includeProvenance":false,"requests":[
                                  {"code":"api:order:read"},
                                  {"code":"api:order:read"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestsJson(51)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(attributesJson(33)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));
    }

    @Test
    void missingApplicationReturnsNotFound() throws Exception {
        when(decisionService.decide(any(), any())).thenThrow(
                new NotFoundException("APPLICATION_NOT_FOUND", "Application was not found"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_FOUND"));
    }

    @Test
    void dependencyFailureReturnsAuthorizationUnavailable() throws Exception {
        when(decisionService.decide(any(), any()))
                .thenThrow(new IllegalStateException("database unavailable"));

        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkJson("api:order:read")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_UNAVAILABLE"));
    }

    @Test
    void oversizedBodyIsRejectedBeforeDecision() throws Exception {
        String oversizedValue = "x".repeat(AuthorizationRequestSizeFilter.MAX_BODY_BYTES);
        mockMvc.perform(post(checkPath())
                        .header("Authorization", "Bearer good-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"ALL","includeProvenance":false,"requests":[
                                  {"code":"api:order:read","data":{
                                    "dataset":"order","action":"read","attributes":[
                                      {"name":"resource.note",
                                       "value":{"type":"STRING","value":"%s"}}]}}]}
                                """.formatted(oversizedValue)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));
    }

    @Test
    void snapshotRejectsInvalidLimit() throws Exception {
        mockMvc.perform(get(
                        "/apis/brainid.tolim.cn/v1alpha1/api/oauth/v20/authorizations")
                        .header("Authorization", "Bearer good-token")
                        .param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTHORIZATION_INPUT_INVALID"));
    }

    private static String checkPath() {
        return "/apis/brainid.tolim.cn/v1alpha1/api/oauth/v20/authorizations/check";
    }

    private static String checkJson(String code) {
        return """
                {"mode":"ALL","includeProvenance":false,"requests":[
                  {"code":"%s"}]}
                """.formatted(code);
    }

    private static String requestsJson(int count) {
        String requests = IntStream.range(0, count)
                .mapToObj(index -> "{\"code\":\"api:order:read" + index + "\"}")
                .collect(Collectors.joining(","));
        return "{\"mode\":\"ALL\",\"includeProvenance\":false,\"requests\":["
                + requests + "]}";
    }

    private static String attributesJson(int count) {
        String attributes = IntStream.range(0, count)
                .mapToObj(index -> "{\"name\":\"resource.field" + index + "\","
                        + "\"value\":{\"type\":\"STRING\",\"value\":\"v\"}}")
                .collect(Collectors.joining(","));
        return """
                {"mode":"ALL","includeProvenance":false,"requests":[
                  {"code":"api:order:read","data":{
                    "dataset":"order","action":"read","attributes":[%s]}}]}
                """.formatted(attributes);
    }

    private static DecisionResult result(boolean allowed, String code) {
        return new DecisionResult(
                allowed,
                DecisionMode.ALL,
                new AuthorizationSubject(
                        "u-1", "alice", "Alice", "d-1", "inst-1", false, true),
                new AuthorizationApplication(
                        "app-1", "Portal", "inst-1",
                        AccessMode.RESTRICTED, DataDefault.NONE, 1),
                List.of(new DecisionItemResult(
                        code,
                        allowed,
                        allowed ? List.of() : List.of(DecisionReason.NOT_GRANTED),
                        List.of(),
                        null)),
                new DecisionVersion(2, 3),
                OffsetDateTime.now());
    }
}
