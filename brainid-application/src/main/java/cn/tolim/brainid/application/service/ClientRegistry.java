package cn.tolim.brainid.application.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.domain.RegisteredClient;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;

public final class ClientRegistry {

    private static final Pattern CLIENT_ID_PATTERN = Pattern.compile("[a-z][a-z0-9._-]{2,63}");
    private static final int SECRET_BYTES = 32;

    private final ClientRepository repository;
    private final CryptoFacade crypto;

    public ClientRegistry(ClientRepository repository, CryptoFacade crypto) {
        this.repository = repository;
        this.crypto = crypto;
    }

    public RegisteredClient register(ClientRegistration registration) {
        validate(registration);
        String rawSecret = crypto.randomTokens().base64Url(SECRET_BYTES);
        NewClient newClient = new NewClient(
                registration.clientId(),
                crypto.passwordHasher().hash(rawSecret),
                registration.name(),
                registration.redirectUris(),
                registration.grantTypes(),
                registration.scopes(),
                registration.accessPaths(),
                registration.ipWhitelist(),
                registration.accessTokenTtlSeconds(),
                registration.refreshTokenTtlSeconds());
        return new RegisteredClient(repository.create(newClient), rawSecret);
    }

    public Optional<Client> findByClientId(String clientId) {
        return repository.findByClientId(clientId);
    }

    public List<Client> findActiveClients() {
        return repository.findActive();
    }

    public boolean verifySecret(String clientId, String rawSecret) {
        Objects.requireNonNull(rawSecret, "rawSecret must not be null");
        return repository.findByClientId(clientId)
                .filter(client -> client.status() == ClientStatus.ACTIVE)
                .map(client -> crypto.passwordHasher().matches(rawSecret, client.clientSecretHash()))
                .orElse(false);
    }

    public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
        return repository.findConsent(clientId, subjectId);
    }

    public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
        return repository.grantConsent(clientId, subjectId, scopes);
    }

    public void revokeConsent(long clientId, String subjectId) {
        repository.revokeConsent(clientId, subjectId);
    }

    private static void validate(ClientRegistration registration) {
        requireClientId(registration.clientId());
        requireNonBlank(registration.name(), "name");
        requireNonEmpty(registration.redirectUris(), "redirectUris");
        registration.redirectUris().forEach(ClientRegistry::requireRedirectUri);
        requireNonEmpty(registration.grantTypes(), "grantTypes");
        registration.grantTypes().forEach(grantType -> requireNonBlank(grantType, "grantTypes"));
        requireNonEmpty(registration.scopes(), "scopes");
        registration.scopes().forEach(scope -> requireNonBlank(scope, "scopes"));
        if (registration.accessTokenTtlSeconds() <= 0) {
            throw new IllegalArgumentException(
                    "accessTokenTtlSeconds must be positive but was " + registration.accessTokenTtlSeconds());
        }
        Integer refreshTokenTtlSeconds = registration.refreshTokenTtlSeconds();
        if (refreshTokenTtlSeconds != null && refreshTokenTtlSeconds <= 0) {
            throw new IllegalArgumentException(
                    "refreshTokenTtlSeconds must be positive but was " + refreshTokenTtlSeconds);
        }
    }

    private static void requireClientId(String clientId) {
        if (!CLIENT_ID_PATTERN.matcher(clientId).matches()) {
            throw new IllegalArgumentException(
                    "clientId must match " + CLIENT_ID_PATTERN.pattern() + " but was " + clientId);
        }
    }

    private static void requireNonBlank(String value, String field) {
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank but was \"" + value + "\"");
        }
    }

    private static void requireNonEmpty(List<String> values, String field) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be empty");
        }
    }

    private static void requireRedirectUri(String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("redirect URI is not a valid URI: " + value, e);
        }
        String scheme = uri.getScheme();
        boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!httpScheme || uri.getHost() == null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "redirect URI must be absolute http(s) without fragment: " + value);
        }
    }
}