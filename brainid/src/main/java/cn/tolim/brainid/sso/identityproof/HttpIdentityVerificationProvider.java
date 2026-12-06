package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderRuntimeConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Optional;

@Component
public class HttpIdentityVerificationProvider implements IdentityVerificationProvider {

    private static final String PROVIDER_NAME = "http";

    private final RestClientFactory clients;
    private final String endpoint;
    private final String apiKey;
    private final int timeoutSeconds;
    private final IdentityProviderConfigService configService;

    @Autowired
    public HttpIdentityVerificationProvider(
            @Value("${brainid.identity.idv.endpoint:}") String endpoint,
            @Value("${brainid.identity.idv.api-key:}") String apiKey,
            @Value("${brainid.identity.idv.timeout-seconds:5}") int timeoutSeconds,
            IdentityProviderConfigService configService) {
        this(HttpIdentityVerificationProvider::client, endpoint, apiKey, timeoutSeconds,
                configService);
    }

    HttpIdentityVerificationProvider(RestClientFactory clients, String endpoint, String apiKey,
                                     int timeoutSeconds,
                                     IdentityProviderConfigService configService) {
        this.clients = clients;
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        this.timeoutSeconds = timeoutSeconds;
        this.configService = configService;
    }

    @Override
    public String name() {
        return PROVIDER_NAME;
    }

    @Override
    public IdvResult start(IdvStartRequest request) {
        IdvResult result = result(post(settings(request.instId()), "/start",
                new StartRequest(request.instId(), request.userId(), request.username())));
        if (result.reference() == null) {
            throw new ConflictException("IDV_PROVIDER_RESPONSE_INVALID",
                    "The identity verification provider did not return a reference");
        }
        return result;
    }

    @Override
    public IdvResult complete(IdvCompleteRequest request) {
        return result(post(settings(null), "/complete", new CompleteRequest(request.reference())));
    }

    private <T> ProviderResponse post(IdentityProviderRuntimeConfig settings, String path,
                                      T payload) {
        if (!StringUtils.hasText(settings.endpoint())) {
            throw new ConflictException("IDV_PROVIDER_NOT_CONFIGURED",
                    "The identity verification provider is not configured");
        }
        try {
            ProviderResponse response = clients.create(settings.timeoutSeconds()).post()
                    .uri(url(settings.endpoint(), path))
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (StringUtils.hasText(settings.apiKey())) {
                            headers.setBearerAuth(settings.apiKey());
                        }
                    })
                    .body(payload)
                    .retrieve()
                    .body(ProviderResponse.class);
            if (response == null) {
                throw new ConflictException("IDV_PROVIDER_UNAVAILABLE",
                        "The identity verification provider returned an empty response");
            }
            return response;
        } catch (RestClientException exception) {
            throw new ConflictException("IDV_PROVIDER_UNAVAILABLE",
                    "The identity verification provider is unavailable", exception);
        }
    }

    private IdentityProviderRuntimeConfig settings(String instId) {
        Optional<IdentityProviderRuntimeConfig> configured = StringUtils.hasText(instId)
                ? configService.runtimeConfig(instId, IdentityProviderType.IDV)
                : configService.currentRuntimeConfig(IdentityProviderType.IDV);
        return configured.orElseGet(
                () -> new IdentityProviderRuntimeConfig(endpoint, apiKey, timeoutSeconds));
    }

    private static String url(String endpoint, String path) {
        String base = endpoint.endsWith("/")
                ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        return base + path;
    }

    private static IdvResult result(ProviderResponse response) {
        IdentityVerificationStatus status;
        try {
            status = IdentityVerificationStatus.fromCode(response.status());
        } catch (IllegalArgumentException exception) {
            throw new ConflictException("IDV_PROVIDER_RESPONSE_INVALID",
                    "The identity verification provider returned an unknown status", exception);
        }
        return new IdvResult(status, response.reference(), response.score(), response.message());
    }

    private static RestClient client(int timeoutSeconds) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    @FunctionalInterface
    interface RestClientFactory {
        RestClient create(int timeoutSeconds);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProviderResponse(String reference, String status, Double score, String message) {
    }

    record StartRequest(String instId, String userId, String username) {
    }

    record CompleteRequest(String reference) {
    }
}