package cn.tolim.brainid.gateway.proxy;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.web.headers.WebHeaders;
import cn.tolim.brainid.gateway.config.GatewayProperties;
import cn.tolim.brainid.gateway.route.GatewayRoutes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class UpstreamClient implements AutoCloseable {

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "connection",
            "keep-alive",
            "proxy-authenticate",
            "proxy-authorization",
            "proxy-connection",
            "te",
            "trailer",
            "transfer-encoding",
            "upgrade");

    private static final Set<String> SKIPPED_REQUEST_HEADERS = Set.of(
            "host",
            "content-length",
            "expect",
            "x-request-id",
            "x-real-ip",
            "client-ip");

    private final HttpClient client;
    private final Duration responseTimeout;

    public UpstreamClient(GatewayProperties properties) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        this.responseTimeout = properties.responseTimeout();
    }

    public void forward(
            HttpServletRequest request, HttpServletResponse response, GatewayRoutes.RouteMatch route)
            throws IOException {
        HttpRequest upstreamRequest = upstreamRequest(request, route);
        HttpResponse<InputStream> upstreamResponse;
        try {
            upstreamResponse = client.send(upstreamRequest, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpstreamUnavailableException("the upstream request was interrupted", e);
        } catch (IOException e) {
            throw new UpstreamUnavailableException("the upstream request failed", e);
        }
        response.setStatus(upstreamResponse.statusCode());
        upstreamResponse.headers().map().forEach((name, values) -> {
            if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                values.forEach(value -> response.addHeader(name, value));
            }
        });
        try (InputStream body = upstreamResponse.body()) {
            body.transferTo(response.getOutputStream());
        }
    }

    private HttpRequest upstreamRequest(
            HttpServletRequest request, GatewayRoutes.RouteMatch route) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(target(request, route))
                .timeout(responseTimeout)
                .method(request.getMethod(), bodyPublisher(request));
        copyRequestHeaders(request, builder);
        if (request.getRemoteAddr() != null && !request.getRemoteAddr().isBlank()) {
            builder.header(WebHeaders.FORWARDED_FOR, request.getRemoteAddr());
        }
        builder.header("X-Forwarded-Proto", request.getScheme());
        builder.header("X-Forwarded-Host", forwardedHost(request));
        RequestContexts.current().ifPresent(context -> builder.header(WebHeaders.TRACE_ID, context.traceId()));
        return builder.build();
    }

    private static void copyRequestHeaders(HttpServletRequest request, HttpRequest.Builder builder) {
        Enumeration<String> names = request.getHeaderNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            String lowerCase = name.toLowerCase(Locale.ROOT);
            if (isSanitizedRequestHeader(lowerCase)) {
                continue;
            }
            Enumeration<String> values = request.getHeaders(name);
            while (values.hasMoreElements()) {
                builder.header(name, values.nextElement());
            }
        }
    }

    // forwarding headers are gateway-owned; client values would let the caller spoof the origin hop
    private static boolean isSanitizedRequestHeader(String lowerCaseName) {
        return HOP_BY_HOP_HEADERS.contains(lowerCaseName)
                || SKIPPED_REQUEST_HEADERS.contains(lowerCaseName)
                || lowerCaseName.startsWith("x-forwarded-")
                || "forwarded".equals(lowerCaseName);
    }

    private static HttpRequest.BodyPublisher bodyPublisher(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method)) {
            return HttpRequest.BodyPublishers.noBody();
        }
        return HttpRequest.BodyPublishers.ofInputStream(() -> inputStream(request));
    }

    private static InputStream inputStream(HttpServletRequest request) {
        try {
            return request.getInputStream();
        } catch (IOException e) {
            throw new UpstreamUnavailableException("the request body could not be read", e);
        }
    }

    private static URI target(HttpServletRequest request, GatewayRoutes.RouteMatch route) {
        URI upstream = route.route().upstream();
        String basePath = upstream.getRawPath();
        String path = pathWithinApplication(request).replace("#", "%23");
        String joined;
        if (basePath == null || basePath.isEmpty() || "/".equals(basePath)) {
            joined = path;
        } else {
            joined = stripTrailingSlash(basePath) + path;
        }
        String query = request.getQueryString();
        if (query != null && !query.isEmpty()) {
            query = query.replace("#", "%23");
        }
        return URI.create(upstream.getScheme() + "://" + upstream.getRawAuthority() + joined
                + (query == null || query.isEmpty() ? "" : "?" + query));
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private static String forwardedHost(HttpServletRequest request) {
        String host = request.getServerName();
        int port = request.getServerPort();
        boolean standardPort = ("http".equals(request.getScheme()) && port == 80)
                || ("https".equals(request.getScheme()) && port == 443);
        return standardPort ? host : host + ":" + port;
    }

    private static String stripTrailingSlash(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }

    @Override
    public void close() {
        client.close();
    }
}