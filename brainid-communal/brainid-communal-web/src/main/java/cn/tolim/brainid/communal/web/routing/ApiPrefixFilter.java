package cn.tolim.brainid.communal.web.routing;

import java.io.IOException;
import java.util.List;

import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.ApiError;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class ApiPrefixFilter extends OncePerRequestFilter {

    private static final List<String> EXEMPT_PATHS = List.of("/", "/favicon.ico");

    private static final List<String> EXEMPT_PREFIXES = List.of(
            "/error", "/actuator", "/swagger-ui", "/v3/api-docs", "/webjars", "/.well-known");

    private final JsonMapper jsonMapper;

    public ApiPrefixFilter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = pathWithinApplication(request);
        if (ApiVersion.isApiPath(path) || isExempt(path)) {
            chain.doFilter(request, response);
            return;
        }
        reject(response);
    }

    private void reject(HttpServletResponse response) throws IOException {
        ApiError error = ApiError.of(
                HttpStatus.NOT_FOUND, WebErrorCodes.ROUTE_NOT_FOUND, "no handler for this route", currentTraceId());
        byte[] body = jsonMapper.writeValueAsBytes(error);
        response.setStatus(HttpStatus.NOT_FOUND.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private static boolean isExempt(String path) {
        if (EXEMPT_PATHS.contains(path)) {
            return true;
        }
        return EXEMPT_PREFIXES.stream().anyMatch(base -> path.equals(base) || path.startsWith(base + "/"));
    }

    private static String currentTraceId() {
        return RequestContexts.current()
                .map(context -> context.traceId())
                .orElse(null);
    }
}