package cn.tolim.brainid.oapi.sdk.adapter;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JDK {@link com.sun.net.httpserver.HttpHandler} routing the BrainID login/logout/session-check endpoints. */
public class HttpHandler implements com.sun.net.httpserver.HttpHandler {
    private static final int MAX_LOGOUT_BODY = 128 * 1024;
    private static final int MAX_CALLBACK_BODY = 8 * 1024 * 1024;

    private final Auth auth;

    public HttpHandler(Auth auth) {
        if (auth == null) {
            throw new ConfigError("auth is required");
        }
        this.auth = auth;
    }

    public Auth getAuth() {
        return auth;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            if (path == null || path.isEmpty()) {
                path = "/";
            }
            Map<String, String> query;
            try {
                query = UrlCodec.parseForm(exchange.getRequestURI().getRawQuery());
            } catch (IllegalArgumentException e) {
                query = new LinkedHashMap<>();
            }
            Map<String, List<String>> headers = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> entry : exchange.getRequestHeaders().entrySet()) {
                headers.put(entry.getKey(), new ArrayList<>(entry.getValue()));
            }
            byte[] body = new byte[0];
            if ("POST".equalsIgnoreCase(method)) {
                if (path.equals(auth.getConfig().getLogoutNotificationPath())) {
                    body = readLimited(exchange.getRequestBody(), MAX_LOGOUT_BODY + 1);
                } else if (path.equals(auth.getConfig().getCallbackPath())) {
                    body = readLimited(exchange.getRequestBody(), MAX_CALLBACK_BODY + 1);
                }
            }
            Request request = new Request(method, path, headers, query, body);
            HttpResponse response;
            try {
                response = auth.handleRoute(request);
            } catch (RuntimeException e) {
                Map<String, Object> serverError = new LinkedHashMap<>();
                serverError.put("error", "server_error");
                response = HttpResponse.builder(500)
                        .header("Content-Type", "application/json")
                        .header("Cache-Control", "no-store")
                        .body(Json.stringifyBytes(serverError))
                        .build();
            }
            if (response == null) {
                Map<String, Object> notFound = new LinkedHashMap<>();
                notFound.put("error", "not_found");
                response = HttpResponse.builder(404)
                        .header("Content-Type", "application/json")
                        .header("Cache-Control", "no-store")
                        .body(Json.stringifyBytes(notFound))
                        .build();
            }
            for (Map.Entry<String, List<String>> entry : response.getHeaders().entrySet()) {
                for (String value : entry.getValue()) {
                    exchange.getResponseHeaders().add(entry.getKey(), value);
                }
            }
            byte[] responseBody = response.getBody();
            if (responseBody.length == 0) {
                exchange.sendResponseHeaders(response.getStatus(), -1);
            } else {
                exchange.sendResponseHeaders(response.getStatus(), responseBody.length);
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(responseBody);
                }
            }
        } finally {
            exchange.close();
        }
    }

    private static byte[] readLimited(InputStream input, int maxBytes) throws IOException {
        byte[] buffer = input.readNBytes(maxBytes);
        return buffer == null ? new byte[0] : buffer;
    }
}
