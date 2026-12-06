package cn.tolim.brainid.communal.web.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class CsrfTokenFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CsrfTokenFilter.class);

    private static final Set<String> STATE_CHANGING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    // Login protocols carry their own request protection, so a double-submit token would only break them.
    private static final List<String> EXEMPT_SIGN_PATHS = List.of(
            "/sign/login", "/sign/passwordless", "/sign/federation", "/sign/face", "/sign/device");

    private static final Set<String> EXEMPT_SIGN_EXACT_PATHS = Set.of(
            "/sign/wsfed", "/sign/wsfederation");

    // The token endpoint issues its own token, so the filter must not add a second cookie for it.
    private static final String TOKEN_PATH = ApiVersion.PREFIX + "/uc/csrf";

    private static final String TRACE_ID = "traceId";

    private static final Pattern UNSAFE_TRACE = Pattern.compile("[^A-Za-z0-9._:-]");

    private final CsrfTokenService tokenService;

    public CsrfTokenFilter(CsrfTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String method = request.getMethod();
        String path = requestPath(request);
        if (STATE_CHANGING_METHODS.contains(method) && requiresToken(path)) {
            if (!tokenService.matches(tokenService.cookieValue(request),
                    request.getHeader(tokenService.headerName()))) {
                LOGGER.info("CSRF token rejected, method={}, path={}, code=CSRF_TOKEN_INVALID, traceId={}",
                        method, path, MDC.get(TRACE_ID));
                writeForbidden(response);
                return;
            }
        } else if (SAFE_METHODS.contains(method) && isApiPath(path) && !path.equals(TOKEN_PATH)) {
            tokenService.currentToken(request, response);
        }
        filterChain.doFilter(request, response);
    }

    private static boolean requiresToken(String path) {
        if (path.equals(ApiVersion.PREFIX + "/uc") || path.startsWith(ApiVersion.PREFIX + "/uc/")) {
            return true;
        }
        if (!path.startsWith(ApiVersion.PREFIX + "/sign/")) {
            return false;
        }
        String relativePath = path.substring(ApiVersion.PREFIX.length());
        for (String exempt : EXEMPT_SIGN_PATHS) {
            if (relativePath.equals(exempt) || relativePath.startsWith(exempt + "/")) {
                return false;
            }
        }
        return !EXEMPT_SIGN_EXACT_PATHS.contains(relativePath);
    }

    private static boolean isApiPath(String path) {
        return path.equals(ApiVersion.PREFIX) || path.startsWith(ApiVersion.PREFIX + "/");
    }

    private static String requestPath(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    private static void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(problemJson());
        response.getWriter().flush();
    }

    private static String problemJson() {
        StringBuilder body = new StringBuilder(160);
        body.append("{\"type\":\"about:blank\"");
        body.append(",\"title\":\"").append(HttpStatus.FORBIDDEN.getReasonPhrase()).append('"');
        body.append(",\"status\":").append(HttpStatus.FORBIDDEN.value());
        body.append(",\"detail\":\"CSRF token validation failed\"");
        body.append(",\"code\":\"CSRF_TOKEN_INVALID\"");
        String traceId = MDC.get(TRACE_ID);
        if (traceId != null && !traceId.isBlank()) {
            body.append(",\"traceId\":\"")
                    .append(UNSAFE_TRACE.matcher(traceId).replaceAll(""))
                    .append('"');
        }
        body.append('}');
        return body.toString();
    }
}