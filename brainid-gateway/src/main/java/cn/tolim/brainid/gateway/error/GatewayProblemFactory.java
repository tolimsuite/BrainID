package cn.tolim.brainid.gateway.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
public final class GatewayProblemFactory {

    private static final Logger LOGGER = LoggerFactory.getLogger(GatewayProblemFactory.class);

    private final ObjectMapper objectMapper;
    private final String problemTypeBaseUri;

    public GatewayProblemFactory(
            ObjectMapper objectMapper,
            @Value("${brainid.problem.type-base-uri}") String problemTypeBaseUri) {
        this.objectMapper = objectMapper;
        this.problemTypeBaseUri = problemTypeBaseUri;
    }

    public byte[] encode(int status, String code, String title, String detail,
                         String correlationId) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(problemType(code.toLowerCase(Locale.ROOT)));
        problem.setTitle(title);
        if (detail != null) {
            problem.setDetail(detail);
        }
        problem.setProperty("code", code);
        problem.setProperty("traceId", correlationId);
        try {
            return objectMapper.writeValueAsBytes(problem);
        } catch (JacksonException exception) {
            LOGGER.error("Failed to encode a gateway problem response", exception);
            return fallback(status, code, correlationId);
        }
    }

    private byte[] fallback(int status, String code, String correlationId) {
        String json = "{\"type\":\"about:blank\",\"title\":\"Gateway error\",\"status\":"
                + status + ",\"code\":\"" + code + "\",\"traceId\":\""
                + correlationId + "\"}";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private URI problemType(String name) {
        return UriComponentsBuilder.fromUriString(problemTypeBaseUri)
                .pathSegment(name)
                .build()
                .toUri();
    }
}
