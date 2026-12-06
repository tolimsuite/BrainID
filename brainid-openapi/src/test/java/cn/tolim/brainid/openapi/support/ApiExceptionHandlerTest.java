package cn.tolim.brainid.openapi.support;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler("/problems");
    private final MockHttpServletRequest request =
            new MockHttpServletRequest("PATCH", "/open/idm/Users/user-1");

    @Test
    void mapsUnsupportedMethodsToMethodNotAllowed() {
        ProblemDetail problem = handler.methodNotAllowed(
                new HttpRequestMethodNotSupportedException("PATCH"), request);

        assertThat(problem.getStatus()).isEqualTo(405);
        assertThat(problem.getProperties()).containsEntry("code", "METHOD_NOT_ALLOWED");
        assertThat(problem.getProperties()).containsKey("traceId");
        assertThat(problem.getType().toString()).isEqualTo("/problems/method_not_allowed");
    }

    @Test
    void mapsUnsupportedMediaTypesToUnsupportedMediaType() {
        ProblemDetail problem = handler.unsupportedMediaType(
                new HttpMediaTypeNotSupportedException("text/plain"), request);

        assertThat(problem.getStatus()).isEqualTo(415);
        assertThat(problem.getProperties()).containsEntry("code", "UNSUPPORTED_MEDIA_TYPE");
        assertThat(problem.getType().toString())
                .isEqualTo("/problems/unsupported_media_type");
    }

    @Test
    void mapsMissingResourcesToNotFound() {
        ProblemDetail problem = handler.resourceNotFound(
                new NoResourceFoundException(HttpMethod.GET, "/open/idm/Unknown", "Unknown"),
                request);

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getProperties()).containsEntry("code", "RESOURCE_NOT_FOUND");
        assertThat(problem.getDetail()).doesNotContain("/open/idm/Unknown");
        assertThat(problem.getType().toString()).isEqualTo("/problems/not_found");
    }
}