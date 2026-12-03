package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.mgpt.support.RequestTraceFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;

@Component
public class ManagementProblemWriter {

    private final ObjectMapper objectMapper;
    private final String problemTypeBaseUri;

    public ManagementProblemWriter(
            @Qualifier("adminCompatibilityMapper") ObjectMapper objectMapper,
            @Value("${brainid.problem.type-base-uri}") String problemTypeBaseUri) {
        this.objectMapper = objectMapper;
        this.problemTypeBaseUri = problemTypeBaseUri;
    }

    public void write(HttpServletResponse response, HttpStatus status,
                      String code, String detail) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(UriComponentsBuilder.fromUriString(problemTypeBaseUri)
                .pathSegment("access_denied")
                .build()
                .toUri());
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setProperty("traceId", MDC.get(RequestTraceFilter.TRACE_ID));
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(problem);
        } catch (JacksonException exception) {
            body = ("{\"status\":" + status.value() + ",\"title\":\""
                    + status.getReasonPhrase() + "\",\"code\":\"" + code + "\"}")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
        response.flushBuffer();
    }
}
