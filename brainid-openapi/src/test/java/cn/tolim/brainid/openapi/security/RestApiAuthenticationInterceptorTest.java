package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.access.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.access.ApplicationAccessService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RestApiAuthenticationInterceptorTest {

    private static final String OPENAPI_PATH =
            "/apis/brainid.tolim.cn/v1alpha1/open/idm/users";
    private static final String APPLICATION_HEADER = "X-BrainID-App-Id";

    private final AppsService appsService = mock(AppsService.class);
    private final ApplicationAccessService applicationAccessService =
            mock(ApplicationAccessService.class);
    private final PasswordReciprocal passwordReciprocal = mock(PasswordReciprocal.class);
    private final QuotaService quotaService = mock(QuotaService.class);
    private final ApplicationCredentialAuthenticator authenticator =
            new ApplicationCredentialAuthenticator(appsService, passwordReciprocal);
    private final RestApiAuthenticationInterceptor interceptor =
            new RestApiAuthenticationInterceptor(authenticator, appsService,
                    applicationAccessService, quotaService);

    @AfterEach
    void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void acceptsValidApplicationCredentialsAndExposesTenant() throws Exception {
        Apps application = application(1, "order", "inst-1", "encoded-secret");
        when(appsService.get("order")).thenReturn(application);
        when(passwordReciprocal.decoder("encoded-secret")).thenReturn("secret");
        MockHttpServletRequest request = request("order:secret");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
        assertThat(request.getAttribute(OpenApiTenant.INST_ID_ATTRIBUTE))
                .isEqualTo("inst-1");
        assertThat(request.getAttribute(OpenApiPrincipal.ATTRIBUTE))
                .isEqualTo(new OpenApiPrincipal("order", "inst-1"));
    }

    @Test
    void countsAnAuthenticatedRequestAgainstTheTenantQuota() throws Exception {
        when(appsService.get("order")).thenReturn(application(1, "order", "inst-1",
                "encoded-secret"));
        when(passwordReciprocal.decoder("encoded-secret")).thenReturn("secret");

        interceptor.preHandle(request("order:secret"), new MockHttpServletResponse(),
                new Object());

        verify(quotaService).check("inst-1", "openapi.requests", 1);
    }

    @Test
    void rejectsWrongSecretAndMissingHeader() throws Exception {
        Apps application = application(1, "order", "inst-1", "encoded-secret");
        when(appsService.get("order")).thenReturn(application);
        when(passwordReciprocal.decoder("encoded-secret")).thenReturn("secret");
        MockHttpServletResponse wrongSecret = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request("order:wrong"),
                wrongSecret, new Object())).isFalse();
        assertThat(wrongSecret.getStatus()).isEqualTo(401);

        MockHttpServletResponse missing = new MockHttpServletResponse();
        assertThat(interceptor.preHandle(new MockHttpServletRequest(),
                missing, new Object())).isFalse();
        assertThat(missing.getStatus()).isEqualTo(401);
    }

    @Test
    void rejectsDisabledApplication() throws Exception {
        when(appsService.get("order")).thenReturn(
                application(4, "order", "inst-1", "encoded-secret"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request("order:secret"), response, new Object()))
                .isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void acceptsPersonalTokenWithOpenApiScopeForReadRequests() throws Exception {
        Apps application = personalTokenApplication("order", "read");
        givenApplicationAccess(application, true);
        MockHttpServletRequest request = personalTokenRequest("GET", "order", "read", "openapi");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(),
                new Object())).isTrue();
        assertThat(request.getAttribute(OpenApiPrincipal.ATTRIBUTE))
                .isEqualTo(new OpenApiPrincipal("order", "inst-1"));
        assertThat(request.getAttribute(OpenApiTenant.INST_ID_ATTRIBUTE)).isEqualTo("inst-1");
        verify(quotaService).check("inst-1", "openapi.requests", 1);
    }

    @Test
    void headRequestsUseTheReadGrant() throws Exception {
        Apps application = personalTokenApplication("order", "read");
        givenApplicationAccess(application, true);
        MockHttpServletRequest request = personalTokenRequest("HEAD", "order", "read",
                "openapi:read");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(),
                new Object())).isTrue();
    }

    @Test
    void acceptsPersonalTokenWithOpenApiWriteScopeForWriteRequests() throws Exception {
        Apps application = personalTokenApplication("order", "write");
        givenApplicationAccess(application, true);
        MockHttpServletRequest request = personalTokenRequest("POST", "order", "write",
                "openapi:write");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(),
                new Object())).isTrue();
        assertThat(request.getAttribute(OpenApiPrincipal.ATTRIBUTE))
                .isEqualTo(new OpenApiPrincipal("order", "inst-1"));
    }

    @Test
    void rejectsPersonalTokenWithoutOpenApiScope() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(
                personalTokenRequest("GET", "order", "read"), response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentType())
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"PAT_SCOPE_REQUIRED\"")
                .contains("openapi:read");
    }

    @Test
    void rejectsPersonalTokenWithoutScopeAttribute() throws Exception {
        MockHttpServletRequest request = personalTokenRequest("GET", "order");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"PAT_SCOPE_REQUIRED\"");
    }

    @Test
    void rejectsReadOnlyOpenApiScopeForWriteRequests() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(
                personalTokenRequest("POST", "order", "write", "openapi:read"),
                response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentAsString())
                .contains("\"code\":\"PAT_SCOPE_REQUIRED\"")
                .contains("openapi:write");
    }

    @Test
    void rejectsPersonalTokenWithoutApplicationHeader() throws Exception {
        MockHttpServletRequest request = personalTokenRequest("GET", null, "openapi");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"PAT_APP_REQUIRED\"")
                .contains(APPLICATION_HEADER);
    }

    @Test
    void rejectsPersonalTokenForApplicationOfAnotherTenant() throws Exception {
        Apps application = personalTokenApplication("order", "read");
        application.setInstId("inst-2");
        when(appsService.get("order", true)).thenReturn(application);
        MockHttpServletRequest request = personalTokenRequest("GET", "order", "openapi");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"PAT_APP_NOT_FOUND\"");
        assertThat(request.getAttribute(OpenApiTenant.INST_ID_ATTRIBUTE)).isNull();
    }

    @Test
    void rejectsPersonalTokenForUnknownApplication() throws Exception {
        MockHttpServletRequest request = personalTokenRequest("GET", "order", "openapi");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"PAT_APP_NOT_FOUND\"");
    }

    @Test
    void rejectsPersonalTokenWhenUserCannotAccessApplication() throws Exception {
        Apps application = personalTokenApplication("order", "read");
        givenApplicationAccess(application, false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(personalTokenRequest("GET", "order", "openapi"),
                response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"PAT_ACCESS_DENIED\"");
        verify(applicationAccessService).check("inst-1", "order", "user-1", false);
    }

    @Test
    void rejectsWriteRequestWhenApplicationOnlyAllowsRead() throws Exception {
        Apps application = personalTokenApplication("order", "read");
        givenApplicationAccess(application, true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(
                personalTokenRequest("POST", "order", "write", "openapi"), response,
                new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentAsString())
                .contains("\"code\":\"PAT_APP_RIGHT_REQUIRED\"")
                .contains("write");
    }

    @Test
    void rejectsApplicationWithoutOpenApiRight() throws Exception {
        Apps application = personalTokenApplication("order", null);
        givenApplicationAccess(application, true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(personalTokenRequest("GET", "order", "openapi"),
                response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(response.getContentAsString())
                .contains("\"code\":\"PAT_APP_RIGHT_REQUIRED\"");
    }

    @Test
    void rejectsPersonalTokenWithoutAnEstablishedPrincipal() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", OPENAPI_PATH);
        request.setAttribute(
                PersonalAccessTokenAuthenticationFilter.AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        request.addHeader(APPLICATION_HEADER, "order");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(response.getContentAsString()).contains("\"code\":\"UNAUTHORIZED\"");
    }

    private static MockHttpServletRequest request(String credential) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Basic " + Base64.getEncoder()
                .encodeToString(credential.getBytes(StandardCharsets.UTF_8)));
        return request;
    }

    private static Apps application(int status, String id, String instId, String secret) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId(instId);
        application.setStatus(status);
        application.setSecret(secret);
        return application;
    }

    private static Apps personalTokenApplication(String id, String openapiRight) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId("inst-1");
        application.setStatus(1);
        application.setOpenapiRight(openapiRight);
        return application;
    }

    private void givenApplicationAccess(Apps application, boolean allowed) {
        when(appsService.get(application.getId(), true)).thenReturn(application);
        when(applicationAccessService.check(application.getInstId(), application.getId(),
                "user-1", false)).thenReturn(
                new ApplicationAccessResult(allowed, application.getId(), "Order"));
    }

    private static MockHttpServletRequest personalTokenRequest(String method, String appId,
                                                              String... scopes) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(false);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        MockHttpServletRequest request = new MockHttpServletRequest(method, OPENAPI_PATH);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION, authentication);
        request.setSession(session);
        request.setAttribute(
                PersonalAccessTokenAuthenticationFilter.AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        request.setAttribute(PersonalAccessTokenAuthenticationFilter.SCOPES_ATTRIBUTE,
                List.of(scopes));
        if (appId != null) {
            request.addHeader(APPLICATION_HEADER, appId);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }
}