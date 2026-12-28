package cn.tolim.brainid.oapi.sdk.adapter;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.model.AuthenticatedPrincipal;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Jakarta Servlet filter that handles BrainID protocol routes, injects the authenticated
 * local session as request attribute {@code brainid.session}, and optionally guards
 * configured protected path prefixes.
 */
public class ServletFilter implements Filter {
    public static final String SESSION_ATTRIBUTE = "brainid.session";
    public static final String PRINCIPAL_ATTRIBUTE = "brainid.principal";
    private static final int MAX_LOGOUT_BODY = 128 * 1024;
    private static final int MAX_CALLBACK_BODY = 8 * 1024 * 1024;

    private final Auth auth;
    private volatile List<String> protectedPrefixes = Collections.emptyList();

    public ServletFilter(Auth auth) {
        this(auth, Collections.emptyList());
    }

    public ServletFilter(Auth auth, Collection<String> protectedPrefixes) {
        if (auth == null) {
            throw new ConfigError("auth is required");
        }
        this.auth = auth;
        setProtectedPrefixes(protectedPrefixes);
    }

    public void setProtectedPrefixes(Collection<String> protectedPrefixes) {
        if (protectedPrefixes == null) {
            this.protectedPrefixes = Collections.emptyList();
            return;
        }
        List<String> list = new ArrayList<>();
        for (String prefix : protectedPrefixes) {
            if (prefix != null && !prefix.isEmpty()) {
                list.add(prefix.startsWith("/") ? prefix : "/" + prefix);
            }
        }
        this.protectedPrefixes = Collections.unmodifiableList(list);
    }

    public List<String> getProtectedPrefixes() {
        return protectedPrefixes;
    }

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void destroy() {
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain filterChain) throws IOException, ServletException {
        if (!(servletRequest instanceof HttpServletRequest request)
                || !(servletResponse instanceof HttpServletResponse response)) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
        }
        String path = resolvePath(request);
        String method = request.getMethod();
        Map<String, List<String>> headers = collectHeaders(request);
        Map<String, String> query;
        try {
            query = UrlCodec.parseForm(request.getQueryString());
        } catch (IllegalArgumentException e) {
            query = new LinkedHashMap<>();
        }
        byte[] body = new byte[0];
        if ("POST".equalsIgnoreCase(method)) {
            if (path.equals(auth.getConfig().getLogoutNotificationPath())) {
                body = readLimited(request.getInputStream(), MAX_LOGOUT_BODY + 1);
            } else if (path.equals(auth.getConfig().getCallbackPath())) {
                body = readLimited(request.getInputStream(), MAX_CALLBACK_BODY + 1);
            }
        }
        Request brainIDRequest = new Request(method, path, headers, query, body);
        AuthenticatedPrincipal principal = null;
        try {
            principal = auth.authenticateRequest(brainIDRequest);
        } catch (RuntimeException ignored) {
            principal = null;
        }
        request.setAttribute(SESSION_ATTRIBUTE, principal == null ? null : principal.getSession());
        request.setAttribute(PRINCIPAL_ATTRIBUTE, principal);
        HttpResponse sdkResponse;
        try {
            sdkResponse = auth.handleRoute(brainIDRequest);
        } catch (RuntimeException e) {
            sdkResponse = HttpResponse.builder(500)
                    .header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store")
                    .body("{\"error\":\"server_error\"}")
                    .build();
        }
        if (sdkResponse != null) {
            writeResponse(response, sdkResponse);
            return;
        }
        if (isProtected(path) && principal == null) {
            Map<String, Object> bodyJson = new LinkedHashMap<>();
            bodyJson.put("error", "unauthorized");
            HttpResponse unauthorized = HttpResponse.builder(401)
                    .header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store")
                    .body(Json.stringifyBytes(bodyJson))
                    .build();
            writeResponse(response, unauthorized);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isProtected(String path) {
        for (String prefix : protectedPrefixes) {
            if (path.equals(prefix) || path.startsWith(prefix.endsWith("/") ? prefix : prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    private static String resolvePath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = uri;
        if (contextPath != null && !contextPath.isEmpty() && path != null && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        return path;
    }

    private static Map<String, List<String>> collectHeaders(HttpServletRequest request) {
        Map<String, List<String>> headers = new LinkedHashMap<>();
        Enumeration<String> names = request.getHeaderNames();
        if (names == null) {
            return headers;
        }
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            List<String> values = new ArrayList<>();
            Enumeration<String> headerValues = request.getHeaders(name);
            if (headerValues != null) {
                while (headerValues.hasMoreElements()) {
                    String value = headerValues.nextElement();
                    if (value != null) {
                        values.add(value);
                    }
                }
            }
            if (!values.isEmpty()) {
                headers.put(name, values);
            }
        }
        return headers;
    }

    private static byte[] readLimited(InputStream input, int maxBytes) throws IOException {
        if (input == null) {
            return new byte[0];
        }
        byte[] bytes = input.readNBytes(maxBytes);
        return bytes == null ? new byte[0] : bytes;
    }

    private static void writeResponse(HttpServletResponse response, HttpResponse sdkResponse)
            throws IOException {
        response.setStatus(sdkResponse.getStatus());
        for (Map.Entry<String, List<String>> entry : sdkResponse.getHeaders().entrySet()) {
            boolean first = true;
            for (String value : entry.getValue()) {
                if (first) {
                    response.setHeader(entry.getKey(), value);
                    first = false;
                } else {
                    response.addHeader(entry.getKey(), value);
                }
            }
        }
        byte[] body = sdkResponse.getBody();
        response.setContentLength(body.length);
        if (body.length > 0) {
            response.getOutputStream().write(body);
        }
        response.flushBuffer();
    }
}
