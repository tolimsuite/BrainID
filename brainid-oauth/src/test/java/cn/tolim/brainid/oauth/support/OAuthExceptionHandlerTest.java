package cn.tolim.brainid.oauth.support;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.oauth.authorization.SessionTerminatedException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthExceptionHandlerTest {

    @Test
    void buildsProblemTypeFromTheConfiguredBaseUri() {
        OAuthExceptionHandler handler =
                new OAuthExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.invalidRequest(new ValidationException(
                "VALIDATION_FAILED", "Request validation failed")).getType())
                .hasToString("https://docs.example.test/problems/validation_failed");
    }

    @Test
    void mapsTerminatedSessionToSessionTerminatedCode() {
        OAuthExceptionHandler handler =
                new OAuthExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.sessionTerminated(
                new SessionTerminatedException("terminated"))
                .getProperties())
                .containsEntry("code", "SESSION_TERMINATED");
        assertThat(handler.sessionTerminated(
                new SessionTerminatedException("terminated"))
                .getStatus())
                .isEqualTo(401);
    }
}
