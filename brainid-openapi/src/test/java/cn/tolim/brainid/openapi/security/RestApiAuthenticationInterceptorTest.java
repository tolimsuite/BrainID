package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RestApiAuthenticationInterceptorTest {

    private final AppsService appsService = mock(AppsService.class);
    private final PasswordReciprocal passwordReciprocal = mock(PasswordReciprocal.class);
    private final QuotaService quotaService = mock(QuotaService.class);
    private final ApplicationCredentialAuthenticator authenticator =
            new ApplicationCredentialAuthenticator(appsService, passwordReciprocal);
    private final RestApiAuthenticationInterceptor interceptor =
            new RestApiAuthenticationInterceptor(authenticator, quotaService);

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
}