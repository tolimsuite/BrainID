package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationManifestFetcherTest {

    private final AtomicInteger responseStatus = new AtomicInteger(200);
    private final AtomicReference<String> responseBody = new AtomicReference<>("{}");
    private final ApplicationManifestFetcher fetcher =
            new ApplicationManifestFetcher();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus.get(), body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void fetchesAndValidatesManifestFromLoginOrigin() {
        responseBody.set("""
                {
                  "appId": "app-1",
                  "appName": "Application"
                }
                """);
        Apps app = app("app-1", "http://localhost:" + port() + "/login");

        ApplicationManifestFetcher.FetchedManifest fetched = fetcher.fetch(app);

        assertThat(fetched.manifest().appId()).isEqualTo("app-1");
        assertThat(fetched.uri().getPath()).isEqualTo("/.well-known/brainid-manifest");
    }

    @Test
    void rejectsManifestFromAnotherApplication() {
        responseBody.set("""
                {
                  "appId": "other-app",
                  "appName": "Other"
                }
                """);
        Apps app = app("app-1", "http://localhost:" + port() + "/login");

        assertThatThrownBy(() -> fetcher.fetch(app))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("application id");
    }

    @Test
    void rejectsMissingLoginUrl() {
        Apps app = app("app-1", null);

        assertThatThrownBy(() -> fetcher.fetch(app))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("loginUrl");
    }

    @Test
    void reportsHttpFailure() {
        responseStatus.set(503);
        responseBody.set("unavailable");
        Apps app = app("app-1", "http://localhost:" + port() + "/login");

        assertThatThrownBy(() -> fetcher.fetch(app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HTTP 503");
    }

    private int port() {
        return server.getAddress().getPort();
    }

    private static Apps app(String id, String loginUrl) {
        Apps app = new Apps();
        app.setId(id);
        app.setLoginUrl(loginUrl);
        app.setInstId("inst-1");
        app.setAppName("Application");
        return app;
    }
}
