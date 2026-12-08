package cn.tolim.brainid.protocol.oauth2.consent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.application.error.ClientErrorCodes;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsent;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

public final class ConsentPageService {

    private final RegisteredClientRepository clients;
    private final OAuth2AuthorizationConsentService consents;

    public ConsentPageService(RegisteredClientRepository clients, OAuth2AuthorizationConsentService consents) {
        this.clients = Objects.requireNonNull(clients, "clients must not be null");
        this.consents = Objects.requireNonNull(consents, "consents must not be null");
    }

    public ConsentPageView load(String clientId, String scope, String principalName) {
        RegisteredClient client = clients.findByClientId(clientId);
        if (client == null) {
            throw new NotFoundException(
                    ClientErrorCodes.CLIENT_NOT_FOUND,
                    "the requesting OAuth2 client is not registered");
        }
        Set<String> granted = grantedScopes(client, principalName);
        List<String> newScopes = new ArrayList<>();
        List<String> grantedScopes = new ArrayList<>();
        boolean openidRequested = false;
        for (String requestedScope : requestedScopes(scope)) {
            if (OidcScopes.OPENID.equals(requestedScope)) {
                openidRequested = true;
            } else if (granted.contains(requestedScope)) {
                grantedScopes.add(requestedScope);
            } else {
                newScopes.add(requestedScope);
            }
        }
        return new ConsentPageView(
                client.getClientId(),
                clientName(client),
                principalName,
                newScopes,
                grantedScopes,
                openidRequested);
    }

    private Set<String> grantedScopes(RegisteredClient client, String principalName) {
        OAuth2AuthorizationConsent consent = consents.findById(client.getId(), principalName);
        return consent == null ? Set.of() : consent.getScopes();
    }

    private static List<String> requestedScopes(String scope) {
        if (scope == null || scope.isBlank()) {
            return List.of();
        }
        LinkedHashSet<String> scopes = new LinkedHashSet<>();
        for (String value : scope.strip().split("\\s+")) {
            if (!value.isEmpty()) {
                scopes.add(value);
            }
        }
        return List.copyOf(scopes);
    }

    private static String clientName(RegisteredClient client) {
        String name = client.getClientName();
        return name == null || name.isBlank() ? client.getClientId() : name;
    }
}