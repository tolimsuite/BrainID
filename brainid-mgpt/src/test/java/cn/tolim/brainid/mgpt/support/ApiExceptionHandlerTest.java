package cn.tolim.brainid.mgpt.support;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    @Test
    void buildsProblemTypeFromTheConfiguredBaseUri() {
        ApiExceptionHandler handler =
                new ApiExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.notFound(new NotFoundException("USER_NOT_FOUND", "User not found"))
                .getType())
                .hasToString("https://docs.example.test/problems/not_found");
    }

    @Test
    void validationProblemKeepsTheSpecificBusinessMessage() {
        ApiExceptionHandler handler =
                new ApiExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.badRequest(new ValidationException(
                "INVALID_GROUP_CATEGORY", "category must not be blank"))
                .getDetail())
                .isEqualTo("category must not be blank");
    }

    @Test
    void unsupportedMethodReturnsMethodNotAllowed() {
        ApiExceptionHandler handler =
                new ApiExceptionHandler("https://docs.example.test/problems");

        assertThat(handler.methodNotAllowed(
                new HttpRequestMethodNotSupportedException("GET")).getStatus())
                .isEqualTo(405);
    }
}
