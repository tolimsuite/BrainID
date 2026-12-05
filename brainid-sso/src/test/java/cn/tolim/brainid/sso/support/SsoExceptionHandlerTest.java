package cn.tolim.brainid.sso.support;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SsoExceptionHandlerTest {

    @Test
    void buildsProblemTypeFromTheConfiguredBaseUri() {
        SsoExceptionHandler handler =
                new SsoExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.invalidRequest(new ValidationException(
                "VALIDATION_FAILED", "Request validation failed")).getType())
                .hasToString("https://docs.example.test/problems/validation_failed");
    }

}
