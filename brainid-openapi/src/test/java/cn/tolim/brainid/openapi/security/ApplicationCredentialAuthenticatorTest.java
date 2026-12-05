package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicationCredentialAuthenticatorTest {

    private final AppsService appsService = mock(AppsService.class);
    private final PasswordReciprocal passwordReciprocal = mock(PasswordReciprocal.class);
    private final ApplicationCredentialAuthenticator authenticator =
            new ApplicationCredentialAuthenticator(appsService, passwordReciprocal);

    @Test
    void authenticatesAnActiveApplicationWithTheMatchingSecret() {
        when(appsService.get("order")).thenReturn(application(1, "order", "inst-1",
                "encoded-secret"));
        when(passwordReciprocal.decoder("encoded-secret")).thenReturn("secret");

        Apps application = authenticator.authenticate(header("order:secret")).orElseThrow();

        assertThat(application.getId()).isEqualTo("order");
        assertThat(application.getInstId()).isEqualTo("inst-1");
    }

    @Test
    void rejectsAWrongSecret() {
        when(appsService.get("order")).thenReturn(application(1, "order", "inst-1",
                "encoded-secret"));
        when(passwordReciprocal.decoder("encoded-secret")).thenReturn("secret");

        assertThat(authenticator.authenticate(header("order:wrong"))).isEmpty();
    }

    @Test
    void rejectsAMissingOrNonBasicAuthorizationHeader() {
        assertThat(authenticator.authenticate(null)).isEmpty();
        assertThat(authenticator.authenticate("Bearer token")).isEmpty();
    }

    @Test
    void rejectsAMalformedBasicCredential() {
        assertThat(authenticator.authenticate("Basic not-base64")).isEmpty();
        assertThat(authenticator.authenticate("Basic " + Base64.getEncoder()
                .encodeToString("order".getBytes(StandardCharsets.UTF_8)))).isEmpty();
    }

    @Test
    void rejectsAnUnknownOrDisabledApplication() {
        when(appsService.get("order")).thenReturn(application(4, "order", "inst-1",
                "encoded-secret"));

        assertThat(authenticator.authenticate(header("order:secret"))).isEmpty();
        assertThat(authenticator.authenticate(header("unknown:secret"))).isEmpty();
    }

    @Test
    void rejectsAnApplicationWhoseSecretCannotBeDecoded() {
        when(appsService.get("order")).thenReturn(application(1, "order", "inst-1",
                "undecodable"));
        when(passwordReciprocal.decoder("undecodable"))
                .thenThrow(new IllegalArgumentException("Unsupported password encoding format"));

        assertThat(authenticator.authenticate(header("order:secret"))).isEmpty();
    }

    private static String header(String credential) {
        return "Basic " + Base64.getEncoder()
                .encodeToString(credential.getBytes(StandardCharsets.UTF_8));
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