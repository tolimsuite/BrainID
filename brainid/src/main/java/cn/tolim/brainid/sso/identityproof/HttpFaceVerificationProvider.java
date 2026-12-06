package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderRuntimeConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Base64;

@Component
@ConditionalOnProperty(name = "brainid.identity.stub", havingValue = "false", matchIfMissing = true)
public class HttpFaceVerificationProvider implements FaceVerificationProvider {

    private static final String PROVIDER_NAME = "http";
    private static final int SUBJECT_MAX_LENGTH = 64;

    private final RestClientFactory clients;
    private final String endpoint;
    private final String apiKey;
    private final int timeoutSeconds;
    private final IdentityProviderConfigService configService;

    @Autowired
    public HttpFaceVerificationProvider(
            @Value("${brainid.identity.face.endpoint:}") String endpoint,
            @Value("${brainid.identity.face.api-key:}") String apiKey,
            @Value("${brainid.identity.face.timeout-seconds:5}") int timeoutSeconds,
            IdentityProviderConfigService configService) {
        this(HttpFaceVerificationProvider::client, endpoint, apiKey, timeoutSeconds, configService);
    }

    HttpFaceVerificationProvider(RestClientFactory clients, String endpoint, String apiKey,
                                 int timeoutSeconds, IdentityProviderConfigService configService) {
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
    public FaceResult verify(FaceVerificationRequest request) {
        IdentityProviderRuntimeConfig settings = settings();
        if (!StringUtils.hasText(settings.endpoint())) {
            throw new ConflictException("FACE_PROVIDER_NOT_CONFIGURED",
                    "The face verification provider is not configured");
        }
        ProviderResponse response;
        try {
            response = clients.create(settings.timeoutSeconds()).post()
                    .uri(settings.endpoint())
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        if (StringUtils.hasText(settings.apiKey())) {
                            headers.setBearerAuth(settings.apiKey());
                        }
                    })
                    .body(new ProviderRequest(request.username(),
                            Base64.getEncoder().encodeToString(request.image())))
                    .retrieve()
                    .body(ProviderResponse.class);
        } catch (RestClientException exception) {
            throw new ConflictException("FACE_PROVIDER_UNAVAILABLE",
                    "The face verification provider is unavailable", exception);
        }
        if (response == null) {
            throw new ConflictException("FACE_PROVIDER_UNAVAILABLE",
                    "The face verification provider returned an empty response");
        }
        double score = response.score() == null ? 0.0d : response.score();
        return new FaceResult(Boolean.TRUE.equals(response.matched()), score,
                truncate(response.subject()), response.message());
    }

    private IdentityProviderRuntimeConfig settings() {
        return configService.currentRuntimeConfig(IdentityProviderType.FACE)
                .orElseGet(
                        () -> new IdentityProviderRuntimeConfig(endpoint, apiKey, timeoutSeconds));
    }

    private static RestClient client(int timeoutSeconds) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    private static String truncate(String subject) {
        if (subject == null) {
            return null;
        }
        return subject.length() > SUBJECT_MAX_LENGTH
                ? subject.substring(0, SUBJECT_MAX_LENGTH) : subject;
    }

    @FunctionalInterface
    interface RestClientFactory {
        RestClient create(int timeoutSeconds);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProviderResponse(Boolean matched, Double score, String subject, String message) {
    }

    record ProviderRequest(String username, String image) {
    }
}