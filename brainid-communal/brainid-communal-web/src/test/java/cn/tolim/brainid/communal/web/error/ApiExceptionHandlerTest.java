package cn.tolim.brainid.communal.web.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.config.WebConfiguration;
import cn.tolim.brainid.communal.web.routing.TestApiPrefixConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ErrorProbeController.class)
@Import({WebConfiguration.class, TestApiPrefixConfiguration.class})
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    private static String probe(String relative) {
        return ApiVersion.path("probe" + relative);
    }

    @Test
    void mapsValidationException() throws Exception {
        mockMvc.perform(get(probe("/validation")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("name is required"));
    }

    @Test
    void mapsUnauthorizedException() throws Exception {
        mockMvc.perform(get(probe("/unauthorized")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"));
    }

    @Test
    void mapsForbiddenException() throws Exception {
        mockMvc.perform(get(probe("/forbidden")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void mapsNotFoundException() throws Exception {
        mockMvc.perform(get(probe("/not-found")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("user missing"));
    }

    @Test
    void mapsConflictException() throws Exception {
        mockMvc.perform(get(probe("/conflict")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_EXISTS"));
    }

    @Test
    void mapsTooManyRequestsException() throws Exception {
        mockMvc.perform(get(probe("/too-many-requests")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.detail").value("too many requests"));
    }

    @Test
    void mapsInvalidRequestBody() throws Exception {
        mockMvc.perform(post(probe("/invalid-body"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value(containsString("name")));
    }

    @Test
    void mapsMissingRequestParameter() throws Exception {
        mockMvc.perform(get(probe("/required-parameter")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("missing request parameter: count"));
    }

    @Test
    void mapsParameterTypeMismatchWithoutExposingDetails() throws Exception {
        mockMvc.perform(get(probe("/required-parameter")).param("count", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("invalid value for parameter: count"))
                .andExpect(content().string(not(containsString("java."))));
    }

    @Test
    void mapsMissingRequestHeader() throws Exception {
        mockMvc.perform(get(probe("/required-header")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("missing request header: X-Probe"));
    }

    @Test
    void mapsMissingRequestPart() throws Exception {
        mockMvc.perform(get(probe("/missing-part")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("missing request part: avatar"));
    }

    @Test
    void mapsOversizedUpload() throws Exception {
        mockMvc.perform(get(probe("/oversized-upload")))
                .andExpect(status().isContentTooLarge())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CONTENT_TOO_LARGE"))
                .andExpect(jsonPath("$.detail").value("request payload exceeds the size limit"));
    }

    @Test
    void hidesUnexpectedErrorDetails() throws Exception {
        mockMvc.perform(get(probe("/unexpected")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.title").value("Internal Server Error"))
                .andExpect(jsonPath("$.detail").value(nullValue()))
                .andExpect(content().string(not(containsString("boom"))));
    }

    @Test
    void hidesBrokenHandlerDefinitionDetails() throws Exception {
        mockMvc.perform(get(probe("/broken-path")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value(nullValue()))
                .andExpect(content().string(not(containsString("MissingPathVariable"))))
                .andExpect(content().string(not(containsString("java."))));
    }

    @Test
    void attachesTraceIdToErrorBody() throws Exception {
        mockMvc.perform(get(probe("/not-found")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.traceId").value(matchesPattern("[0-9a-f]{32}")));
    }

    @Test
    void mapsUnknownRouteToRouteNotFound() throws Exception {
        mockMvc.perform(get(probe("/missing")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROUTE_NOT_FOUND"));
    }

    @Test
    void mapsUnsupportedMethod() throws Exception {
        mockMvc.perform(post(probe("/validation")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void mapsUnsupportedContentType() throws Exception {
        mockMvc.perform(post(probe("/invalid-body"))
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("name"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void mapsUnreadableBody() throws Exception {
        mockMvc.perform(post(probe("/invalid-body"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}