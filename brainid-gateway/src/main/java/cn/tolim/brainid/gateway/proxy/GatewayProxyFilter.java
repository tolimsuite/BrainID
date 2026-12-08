package cn.tolim.brainid.gateway.proxy;

import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.core.http.BearerTokens;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;
import cn.tolim.brainid.communal.web.error.ApiError;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.gateway.error.GatewayErrorCodes;
import cn.tolim.brainid.gateway.route.GatewayRoutes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Order(Ordered.HIGHEST_PRECEDENCE + 40)
public final class GatewayProxyFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(GatewayProxyFilter.class);

    private final GatewayRoutes routes;
    private final JwtTokenVerifier verifier;
    private final UpstreamClient upstream;
    private final JsonMapper jsonMapper;

    public GatewayProxyFilter(
            GatewayRoutes routes, JwtTokenVerifier verifier, UpstreamClient upstream, JsonMapper jsonMapper) {
        this.routes = routes;
        this.verifier = verifier;
        this.upstream = upstream;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !ApiVersion.isApiPath(pathWithinApplication(request));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = pathWithinApplication(request);
        if (hasUnsafePath(path)) {
            reject(response, HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST,
                    "the request path is not allowed");
            return;
        }
        Optional<GatewayRoutes.RouteMatch> match = routes.match(path);
        if (match.isEmpty()) {
            reject(response, HttpStatus.NOT_FOUND, WebErrorCodes.ROUTE_NOT_FOUND, "no route for this request");
            return;
        }
        GatewayRoutes.RouteMatch route = match.get();
        if (route.route().authenticationRequired() && !isCorsPreflight(request)
                && !authenticated(request, response, path)) {
            return;
        }
        try {
            upstream.forward(request, response, route);
        } catch (UpstreamUnavailableException e) {
            log.error("gateway request failed {}", LogFields.of()
                    .with("route", route.route().id())
                    .with("method", request.getMethod())
                    .with("path", path)
                    .with("outcome", "upstream_unavailable")
                    .text(), e);
            if (!response.isCommitted()) {
                reject(response, HttpStatus.BAD_GATEWAY, GatewayErrorCodes.UPSTREAM_UNAVAILABLE,
                        "the upstream service is unavailable");
            }
        }
    }

    private static boolean isCorsPreflight(HttpServletRequest request) {
        return "OPTIONS".equals(request.getMethod())
                && request.getHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD) != null;
    }

    // dot segments and encoded separators can change how the upstream normalizes the forwarded path
    private static boolean hasUnsafePath(String path) {
        String lowerCase = path.toLowerCase(Locale.ROOT);
        if (lowerCase.contains("%2e") || lowerCase.contains("%2f") || lowerCase.contains("%5c")
                || lowerCase.contains("%00") || path.indexOf('\\') >= 0 || path.indexOf('\0') >= 0) {
            return true;
        }
        for (String segment : path.split("/", -1)) {
            if (".".equals(segment) || "..".equals(segment)) {
                return true;
            }
        }
        return false;
    }

    private boolean authenticated(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        String token = BearerTokens.fromHeader(request.getHeader(HttpHeaders.AUTHORIZATION)).orElse(null);
        if (token != null && verifier.verify(token).isPresent()) {
            return true;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        reject(response, HttpStatus.UNAUTHORIZED, GatewayErrorCodes.INVALID_TOKEN,
                "missing or invalid bearer token");
        log.info("gateway rejected request {}", LogFields.of()
                .with("method", request.getMethod())
                .with("path", path)
                .with("code", GatewayErrorCodes.INVALID_TOKEN)
                .with("outcome", "unauthenticated")
                .text());
        return false;
    }

    private void reject(HttpServletResponse response, HttpStatus status, String code, String detail)
            throws IOException {
        ApiError error = ApiError.of(status, code, detail, traceId());
        byte[] body = jsonMapper.writeValueAsBytes(error);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }

    private static String traceId() {
        return RequestContexts.current().map(context -> context.traceId()).orElse(null);
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}