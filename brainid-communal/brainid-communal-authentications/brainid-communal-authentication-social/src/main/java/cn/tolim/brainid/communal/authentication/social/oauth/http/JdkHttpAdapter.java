package cn.tolim.brainid.communal.authentication.social.oauth.http;

import cn.tolim.brainid.communal.authentication.social.oauth.constant.MediaType;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthHttpException;
import cn.tolim.brainid.communal.authentication.social.oauth.util.MapUtil;

import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class JdkHttpAdapter implements HttpClientAdapter {

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 HttpClientAdapter";

    private final HttpConfig httpConfig;

    public JdkHttpAdapter() {
        this(new HttpConfig());
    }

    public JdkHttpAdapter(HttpConfig httpConfig) {
        this.httpConfig = httpConfig;
    }

    private static String appendParams(String url, Map<String, String> params, boolean encode) {
        String query = MapUtil.parseMapToString(params, encode);
        if (query.isEmpty()) {
            return url;
        }
        if (url.endsWith("?") || url.endsWith("&")) {
            return url + query;
        }
        return url + (url.contains("?") ? "&" : "?") + query;
    }

    private static boolean hasContentType(HttpHeader header) {
        return header != null && header.getHeaders().keySet().stream()
                .anyMatch("Content-Type"::equalsIgnoreCase);
    }

    private AdapterHttpResponse execute(HttpRequest.Builder builder) {
        builder.header("User-Agent", USER_AGENT);
        try {
            HttpClient client = buildClient();
            HttpResponse<String> response = client.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new AdapterHttpResponse(response.statusCode() >= 200 && response.statusCode() < 300,
                    response.statusCode(), response.headers().map(), response.body(), null);
        } catch (IOException | IllegalArgumentException e) {
            return new AdapterHttpResponse(false, 500, null, null, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AdapterHttpResponse(false, 500, null, null, e.getMessage());
        }
    }

    private HttpClient buildClient() {
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(httpConfig.getTimeout()));
        if (httpConfig.getProxy() != null) {
            builder.proxy(new JdkHttpProxySelector(httpConfig));
        }
        return builder.build();
    }

    @Override
    public AdapterHttpResponse get(String url) {
        return get(url, null, false);
    }

    @Override
    public AdapterHttpResponse get(String url, Map<String, String> params, boolean encode) {
        return get(url, params, null, encode);
    }

    @Override
    public AdapterHttpResponse get(String url, Map<String, String> params, HttpHeader header, boolean encode) {
        String requestUrl = appendParams(url, params, encode);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(requestUrl))
                .GET()
                .timeout(Duration.ofMillis(httpConfig.getTimeout()));
        if (header != null) {
            MapUtil.forEach(header.getHeaders(), builder::header);
        }
        return execute(builder);
    }

    @Override
    public AdapterHttpResponse post(String url) {
        return post(url, (String) null);
    }

    @Override
    public AdapterHttpResponse post(String url, String data) {
        return post(url, data, null);
    }

    @Override
    public AdapterHttpResponse post(String url, String data, HttpHeader header) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(httpConfig.getTimeout()));
        if (data != null && !data.isEmpty()) {
            builder.POST(HttpRequest.BodyPublishers.ofString(data, StandardCharsets.UTF_8));
            if (!hasContentType(header)) {
                builder.header("Content-Type", MediaType.APPLICATION_JSON_UTF8);
            }
        } else {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        }
        if (header != null) {
            MapUtil.forEach(header.getHeaders(), builder::header);
        }
        return execute(builder);
    }

    @Override
    public AdapterHttpResponse post(String url, Map<String, String> params, boolean encode) {
        return post(url, params, null, encode);
    }

    @Override
    public AdapterHttpResponse post(String url, Map<String, String> params, HttpHeader header, boolean encode) {
        return post(appendParams(url, params, encode), null, header);
    }

    public static class JdkHttpProxySelector extends ProxySelector {

        private final HttpConfig httpConfig;

        public JdkHttpProxySelector(HttpConfig httpConfig) {
            this.httpConfig = httpConfig;
        }

        @Override
        public List<Proxy> select(URI uri) {
            return Collections.singletonList(httpConfig.getProxy());
        }

        @Override
        public void connectFailed(URI uri, SocketAddress socketAddress, IOException exception) {
            throw new AuthHttpException("Proxy connection failed", exception);
        }
    }
}
