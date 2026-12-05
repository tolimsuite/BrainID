package cn.tolim.brainid.communal.data.risk;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public final class RiskProblemWriter {

    private static final String TRACE_ID_KEY = "traceId";
    private static final String DEFAULT_TYPE = "about:blank";
    private static final Pattern UNSAFE_TRACE =
            Pattern.compile("[^A-Za-z0-9._:-]");

    private RiskProblemWriter() {
    }

    public static void write(HttpServletResponse response, HttpStatus status, String code,
                             String detail, Integer retryAfterSeconds) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(DEFAULT_TYPE));
        problem.setTitle(status.getReasonPhrase());
        if (retryAfterSeconds != null) {
            response.setHeader("Retry-After", Integer.toString(retryAfterSeconds));
        }
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json(problem, code));
        response.getWriter().flush();
    }

    private static String json(ProblemDetail problem, String code) {
        String traceId = MDC.get(TRACE_ID_KEY);
        StringBuilder body = new StringBuilder(160);
        body.append("{\"type\":\"").append(escape(problem.getType().toString())).append('"');
        body.append(",\"title\":\"").append(escape(problem.getTitle())).append('"');
        body.append(",\"status\":").append(problem.getStatus());
        body.append(",\"detail\":\"").append(escape(problem.getDetail())).append('"');
        body.append(",\"code\":\"").append(escape(code)).append('"');
        if (traceId != null && !traceId.isBlank()) {
            body.append(",\"traceId\":\"")
                    .append(escape(UNSAFE_TRACE.matcher(traceId).replaceAll("")))
                    .append('"');
        }
        body.append('}');
        return body.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                default -> escaped.append(character < 0x20 ? ' ' : character);
            }
        }
        return escaped.toString();
    }
}