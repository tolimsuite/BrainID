package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestException;
import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestLoader;
import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestServlet;
import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class ApplicationManifestFetcher {

    private static final int MAX_MANIFEST_BYTES = 1_048_576;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final BrainIdManifestLoader loader = new BrainIdManifestLoader();

    public FetchedManifest fetch(Apps app) {
        URI manifestUri = manifestUri(app);
        HttpRequest request = HttpRequest.newBuilder(manifestUri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", "brainid-manifest-sync/0.1.0")
                .GET()
                .build();
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Manifest request was interrupted: " + manifestUri, exception);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Manifest request failed: " + manifestUri, exception);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "Manifest request returned HTTP " + response.statusCode()
                            + ": " + manifestUri);
        }
        byte[] body = response.body();
        if (body == null || body.length == 0) {
            throw new ValidationException(
                    "MANIFEST_EMPTY", "Manifest response is empty");
        }
        if (body.length > MAX_MANIFEST_BYTES) {
            throw new ValidationException(
                    "MANIFEST_TOO_LARGE", "Manifest exceeds 1 MiB");
        }
        BrainIdManifest manifest;
        try {
            manifest = loader.loadJson(new ByteArrayInputStream(body));
        } catch (BrainIdManifestException exception) {
            throw new ValidationException(
                    "MANIFEST_INVALID",
                    "Manifest content is invalid",
                    exception);
        }
        if (!app.getId().equals(manifest.appId())) {
            throw new ValidationException(
                    "MANIFEST_APP_ID_MISMATCH",
                    "Manifest appId must equal the registered application id");
        }
        return new FetchedManifest(manifestUri, manifest);
    }

    private static URI manifestUri(Apps app) {
        String loginUrl = app.getLoginUrl();
        if (loginUrl == null || loginUrl.isBlank()) {
            throw new ValidationException(
                    "MANIFEST_URL_MISSING",
                    "Application loginUrl is required to fetch the manifest");
        }
        URI login;
        try {
            login = new URI(loginUrl);
        } catch (URISyntaxException exception) {
            throw new ValidationException(
                    "MANIFEST_URL_INVALID",
                    "Application loginUrl is invalid", exception);
        }
        String scheme = login.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http")
                && !scheme.equalsIgnoreCase("https"))
                || login.getHost() == null) {
            throw new ValidationException(
                    "MANIFEST_URL_INVALID",
                    "Application loginUrl must use http or https");
        }
        try {
            return new URI(
                    scheme,
                    null,
                    login.getHost(),
                    login.getPort(),
                    BrainIdManifestServlet.MANIFEST_PATH,
                    null,
                    null);
        } catch (URISyntaxException exception) {
            throw new ValidationException(
                    "MANIFEST_URL_INVALID",
                    "Application manifest URL is invalid", exception);
        }
    }

    public record FetchedManifest(URI uri, BrainIdManifest manifest) {
    }
}
